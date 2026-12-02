package com.peopledesk.leave;

import com.peopledesk.attendance.Attendance;
import com.peopledesk.attendance.AttendanceRepository;
import com.peopledesk.attendance.AttendanceStatus;
import com.peopledesk.audit.AuditService;
import com.peopledesk.auth.AppUserDetails;
import com.peopledesk.common.BusinessException;
import com.peopledesk.employee.Employee;
import com.peopledesk.employee.EmployeeRepository;
import com.peopledesk.notification.Notifier;
import com.peopledesk.settings.SettingsService;
import com.peopledesk.user.Role;
import com.peopledesk.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class LeaveService {

    private final LeaveRequestRepository requests;
    private final EmployeeRepository employees;
    private final AttendanceRepository attendance;
    private final UserRepository users;
    private final SettingsService settings;
    private final Notifier notifier;
    private final AuditService audit;

    // ------------------------------------------------------------ employee

    @Transactional
    public LeaveRequest apply(AppUserDetails me, LeaveForm f) {
        if (me.getEmployeeId() == null) throw new BusinessException("Your account is not linked to an employee profile.");
        Employee emp = employees.findById(me.getEmployeeId()).filter(Employee::isActive)
                .orElseThrow(() -> new BusinessException("Your employee profile is not active."));
        if (f.getEndDate().isBefore(f.getStartDate())) throw new BusinessException("The end date cannot be earlier than the start date.");

        List<LocalDate> workDays = settings.workingDaysBetween(f.getStartDate(), f.getEndDate());
        if (workDays.isEmpty()) throw new BusinessException("The selected dates contain no working days (weekly offs and holidays are excluded).");

        if (requests.existsOverlap(emp.getId(), f.getStartDate(), f.getEndDate())) {
            throw new BusinessException("You already have a pending or approved leave request overlapping these dates.");
        }
        if (f.getLeaveType() != LeaveType.UNPAID) {
            int annual = settings.annualDays(f.getLeaveType());
            long committed = committed(emp.getId(), f.getLeaveType(), f.getStartDate().getYear());
            if (committed + workDays.size() > annual) {
                throw new BusinessException("Not enough " + f.getLeaveType().getLabel() + " balance. You need " + workDays.size()
                        + " working day(s) but only " + Math.max(annual - committed, 0) + " remain this year.");
            }
        }

        LeaveRequest r = new LeaveRequest();
        r.setEmployee(emp);
        r.setLeaveType(f.getLeaveType());
        r.setStartDate(f.getStartDate());
        r.setEndDate(f.getEndDate());
        r.setDays(workDays.size());
        r.setReason(f.getReason().trim());
        r.setStatus(LeaveStatus.PENDING);
        requests.save(r);

        audit.log("LEAVE_REQUESTED", "LeaveRequest", r.getId(),
                emp.getEmployeeCode() + " " + r.getLeaveType() + " " + r.getStartDate() + " to " + r.getEndDate() + " (" + r.getDays() + " days)");
        notifier.leaveSubmitted(r);
        return r;
    }

    @Transactional
    public void cancel(Long id, AppUserDetails me) {
        LeaveRequest r = get(id);
        if (me.getEmployeeId() == null || !r.getEmployee().getId().equals(me.getEmployeeId())) {
            throw new AccessDeniedException("You can only cancel your own requests.");
        }
        if (r.getStatus() != LeaveStatus.PENDING) throw new BusinessException("Only pending requests can be cancelled.");
        r.setStatus(LeaveStatus.CANCELLED);
        audit.log("LEAVE_CANCELLED", "LeaveRequest", id, "cancelled by employee");
    }

    // ------------------------------------------------------------ HR / Admin

    /** Approve or reject. Approval also marks the working days as Leave in attendance. */
    @Transactional
    public LeaveRequest decide(Long id, boolean approve, String comment, AppUserDetails actor) {
        LeaveRequest r = get(id);
        if (r.getStatus() != LeaveStatus.PENDING) throw new BusinessException("This request has already been decided.");

        if (actor.getEmployeeId() != null && actor.getEmployeeId().equals(r.getEmployee().getId())) {
            throw new BusinessException("You cannot decide your own leave request. Another approver must do it.");
        }
        // Requests from HR or Admin accounts can only be decided by an Admin.
        Role requesterRole = users.findByEmployeeId(r.getEmployee().getId()).map(u -> u.getRole()).orElse(Role.EMPLOYEE);
        if (requesterRole != Role.EMPLOYEE && actor.getRole() != Role.ADMIN) {
            throw new BusinessException("Only an Admin can decide leave requests from HR or Admin accounts.");
        }
        String clean = comment == null ? "" : comment.trim();
        if (!approve && clean.isEmpty()) throw new BusinessException("Please add a comment when rejecting a request.");
        if (clean.length() > 300) throw new BusinessException("Keep the comment under 300 characters.");

        r.setStatus(approve ? LeaveStatus.APPROVED : LeaveStatus.REJECTED);
        r.setDecidedBy(actor.getUsername());
        r.setDecidedAt(LocalDateTime.now());
        r.setDecisionComment(clean.isEmpty() ? null : clean);

        if (approve) markAttendance(r);

        audit.log(approve ? "LEAVE_APPROVED" : "LEAVE_REJECTED", "LeaveRequest", id,
                r.getEmployee().getEmployeeCode() + " " + r.getStartDate() + " to " + r.getEndDate());
        notifier.leaveDecided(r);
        return r;
    }

    private void markAttendance(LeaveRequest r) {
        for (LocalDate d : settings.workingDaysBetween(r.getStartDate(), r.getEndDate())) {
            if (attendance.findByEmployeeIdAndWorkDate(r.getEmployee().getId(), d).isPresent()) continue;
            Attendance a = new Attendance();
            a.setEmployee(r.getEmployee());
            a.setWorkDate(d);
            a.setStatus(AttendanceStatus.LEAVE);
            attendance.save(a);
        }
    }

    // ------------------------------------------------------------ reading

    @Transactional(readOnly = true)
    public Page<LeaveRequest> search(Long empId, LeaveStatus status, LeaveType type, LocalDate from, LocalDate to, int page) {
        return requests.search(empId, status, type, from, to, PageRequest.of(Math.max(page, 0), 10));
    }

    @Transactional(readOnly = true)
    public List<BalanceRow> balances(Long employeeId) {
        int year = LocalDate.now().getYear();
        LocalDate from = LocalDate.of(year, 1, 1);
        LocalDate to = LocalDate.of(year, 12, 31);
        List<BalanceRow> rows = new ArrayList<>();
        for (LeaveType type : LeaveType.values()) {
            int annual = settings.annualDays(type);
            long approved = requests.sumDays(employeeId, type, LeaveStatus.APPROVED, from, to);
            long pending = requests.sumDays(employeeId, type, LeaveStatus.PENDING, from, to);
            boolean unlimited = type == LeaveType.UNPAID;
            rows.add(new BalanceRow(type, annual, approved, pending, unlimited ? 0 : annual - approved - pending, unlimited));
        }
        return rows;
    }

    private long committed(Long empId, LeaveType type, int year) {
        LocalDate from = LocalDate.of(year, 1, 1);
        LocalDate to = LocalDate.of(year, 12, 31);
        return requests.sumDays(empId, type, LeaveStatus.APPROVED, from, to)
                + requests.sumDays(empId, type, LeaveStatus.PENDING, from, to);
    }

    private LeaveRequest get(Long id) {
        return requests.findById(id).orElseThrow(() -> new BusinessException("Leave request not found."));
    }
}
