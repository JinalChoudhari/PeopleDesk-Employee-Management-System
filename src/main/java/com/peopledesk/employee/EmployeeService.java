package com.peopledesk.employee;

import com.peopledesk.audit.AuditService;
import com.peopledesk.auth.AppUserDetails;
import com.peopledesk.common.BusinessException;
import com.peopledesk.department.Department;
import com.peopledesk.department.DepartmentRepository;
import com.peopledesk.user.AppUser;
import com.peopledesk.user.Role;
import com.peopledesk.user.UserRepository;
import com.peopledesk.verification.ContactVerificationService;
import com.peopledesk.verification.ContactVerificationService.Channel;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class EmployeeService {

    private final EmployeeRepository employees;
    private final DepartmentRepository departments;
    private final UserRepository users;
    private final PhotoStorageService photos;
    private final AuditService audit;
    private final ContactVerificationService verification;

    @Transactional(readOnly = true)
    public Page<Employee> search(String q, Long deptId, String designation, EmploymentStatus status, int page) {
        return employees.search(like(q), deptId, like(designation), status,
                PageRequest.of(Math.max(page, 0), 10, Sort.by("fullName")));
    }

    @Transactional(readOnly = true)
    public Employee get(Long id) {
        return employees.findById(id).orElseThrow(() -> new BusinessException("Employee not found."));
    }

    @Transactional(readOnly = true)
    public AppUser accountOf(Long employeeId) {
        return users.findByEmployeeId(employeeId).orElse(null);
    }

    @Transactional
    public Employee create(EmployeeForm f, MultipartFile photo, AppUserDetails actor) {
        checkEmailFree(f.getEmail(), null);
        // The email and mobile must have been proven (code sent to them) before anything is saved.
        verification.consume(actor.getId(), Channel.EMAIL, f.getEmail());
        verification.consume(actor.getId(), Channel.SMS, f.getMobile());
        Employee e = new Employee();
        e.setEmployeeCode(resolveCode(f.getEmployeeCode()));
        apply(e, f);
        e.setStatus(EmploymentStatus.ACTIVE);
        if (photo != null && !photo.isEmpty()) e.setPhotoPath(photos.save(photo));
        employees.save(e);
        audit.log("EMPLOYEE_CREATED", "Employee", e.getId(), e.getEmployeeCode() + " " + e.getFullName());
        return e;
    }

    @Transactional
    public Employee update(Long id, EmployeeForm f, MultipartFile photo, AppUserDetails actor) {
        Employee e = get(id);
        checkCanEdit(e, actor);
        checkEmailFree(f.getEmail(), id);
        if (!f.getEmail().trim().equalsIgnoreCase(e.getEmail())) verification.consume(actor.getId(), Channel.EMAIL, f.getEmail());
        if (!f.getMobile().trim().equals(e.getMobile())) verification.consume(actor.getId(), Channel.SMS, f.getMobile());

        List<String> changed = new ArrayList<>();
        track(changed, "name", e.getFullName(), f.getFullName().trim());
        track(changed, "email", e.getEmail(), f.getEmail().trim().toLowerCase());
        track(changed, "mobile", e.getMobile(), blankToNull(f.getMobile()));
        track(changed, "designation", e.getDesignation(), blankToNull(f.getDesignation()));
        if (!Objects.equals(e.getDepartment().getId(), f.getDepartmentId())) changed.add("department");
        Long oldManager = e.getManager() != null ? e.getManager().getId() : null;
        if (!Objects.equals(oldManager, f.getManagerId())) changed.add("manager");
        if (!Objects.equals(e.getJoiningDate(), f.getJoiningDate())) changed.add("joining date");

        apply(e, f);
        if (photo != null && !photo.isEmpty()) {
            String old = e.getPhotoPath();
            e.setPhotoPath(photos.save(photo));
            photos.delete(old);
            changed.add("photo");
        }
        // keep the login email in sync with the profile email
        users.findByEmployeeId(id).ifPresent(u -> {
            if (!u.getEmail().equalsIgnoreCase(e.getEmail())) {
                if (users.existsByEmailIgnoreCase(e.getEmail())) throw new BusinessException("That email is already used by another login account.");
                u.setEmail(e.getEmail());
            }
        });
        audit.log("EMPLOYEE_UPDATED", "Employee", id, e.getEmployeeCode() + " changed: " + (changed.isEmpty() ? "no fields" : String.join(", ", changed)));
        return e;
    }

    /** Employee editing their own permitted fields (mobile, address, photo). */
    @Transactional
    public void updateOwnProfile(Long actorUserId, Long employeeId, String mobile, String address, MultipartFile photo) {
        Employee e = get(employeeId);
        String m = blankToNull(mobile);
        if (m == null || !m.matches("^\\+?[0-9]{10,15}$")) throw new BusinessException("Enter a mobile number of 10 to 15 digits.");
        if (!m.equals(e.getMobile())) verification.consume(actorUserId, Channel.SMS, m);
        String a = blankToNull(address);
        if (a != null && a.length() > 300) throw new BusinessException("Address can be at most 300 characters.");
        e.setMobile(m);
        e.setAddress(a);
        if (photo != null && !photo.isEmpty()) {
            String old = e.getPhotoPath();
            e.setPhotoPath(photos.save(photo));
            photos.delete(old);
        }
        audit.log("PROFILE_UPDATED", "Employee", employeeId, "own profile updated");
    }

    /** Soft delete: history is kept, the profile becomes Inactive and the login is disabled. Admin only. */
    @Transactional
    public void deactivate(Long id, AppUserDetails actor) {
        requireAdmin(actor);
        if (id.equals(actor.getEmployeeId())) throw new BusinessException("You cannot deactivate your own profile.");
        Employee e = get(id);
        e.setStatus(EmploymentStatus.INACTIVE);
        users.findByEmployeeId(id).ifPresent(u -> u.setEnabled(false));
        audit.log("EMPLOYEE_DEACTIVATED", "Employee", id, e.getEmployeeCode() + " " + e.getFullName());
    }

    @Transactional
    public void activate(Long id, AppUserDetails actor) {
        requireAdmin(actor);
        Employee e = get(id);
        if (!e.getDepartment().isActive()) throw new BusinessException("Move this employee to an active department before reactivating.");
        e.setStatus(EmploymentStatus.ACTIVE);
        users.findByEmployeeId(id).ifPresent(u -> u.setEnabled(true));
        audit.log("EMPLOYEE_ACTIVATED", "Employee", id, e.getEmployeeCode() + " " + e.getFullName());
    }

    /** HR must not edit anything belonging to an Admin account. */
    public void checkCanEdit(Employee target, AppUserDetails actor) {
        if (actor.getRole() == Role.HR
                && users.findByEmployeeId(target.getId()).map(u -> u.getRole() == Role.ADMIN).orElse(false)) {
            throw new AccessDeniedException("HR cannot manage Admin accounts.");
        }
    }

    // ----------------------------------------------------------------- helpers

    private void apply(Employee e, EmployeeForm f) {
        e.setFullName(f.getFullName().trim());
        e.setEmail(f.getEmail().trim().toLowerCase());
        e.setMobile(blankToNull(f.getMobile()));
        e.setAddress(blankToNull(f.getAddress()));
        e.setDesignation(blankToNull(f.getDesignation()));
        e.setJoiningDate(f.getJoiningDate());

        Department d = departments.findById(f.getDepartmentId()).orElseThrow(() -> new BusinessException("Department not found."));
        boolean unchanged = e.getDepartment() != null && e.getDepartment().getId().equals(d.getId());
        if (!d.isActive() && !unchanged) throw new BusinessException("That department is inactive.");
        e.setDepartment(d);

        if (f.getManagerId() == null) {
            e.setManager(null);
        } else {
            if (e.getId() != null && e.getId().equals(f.getManagerId())) throw new BusinessException("An employee cannot be their own manager.");
            Employee m = employees.findById(f.getManagerId()).filter(Employee::isActive)
                    .orElseThrow(() -> new BusinessException("Choose an active employee as manager."));
            e.setManager(m);
        }
    }

    private void checkEmailFree(String email, Long selfId) {
        String clean = email.trim().toLowerCase();
        boolean taken = selfId == null ? employees.existsByEmailIgnoreCase(clean)
                                       : employees.existsByEmailIgnoreCaseAndIdNot(clean, selfId);
        if (taken) throw new BusinessException("Another employee already uses that email address.");
    }

    private String resolveCode(String requested) {
        if (requested != null && !requested.isBlank()) {
            String code = requested.trim().toUpperCase();
            if (!code.matches("^[A-Z0-9-]{3,20}$")) throw new BusinessException("Employee ID may contain letters, numbers and dashes (3 to 20 characters).");
            if (employees.existsByEmployeeCodeIgnoreCase(code)) throw new BusinessException("That employee ID is already in use.");
            return code;
        }
        long next = employees.maxId() + 1;
        String code = String.format("EMP%04d", next);
        while (employees.existsByEmployeeCodeIgnoreCase(code)) code = String.format("EMP%04d", ++next);
        return code;
    }

    private void requireAdmin(AppUserDetails actor) {
        if (actor.getRole() != Role.ADMIN) throw new AccessDeniedException("Only an Admin can do this.");
    }

    private void track(List<String> changed, String field, String oldValue, String newValue) {
        if (!Objects.equals(oldValue, newValue)) changed.add(field);
    }

    private String like(String s) {
        return (s == null || s.isBlank()) ? null : "%" + s.trim().toLowerCase() + "%";
    }

    private String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }
}
