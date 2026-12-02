package com.peopledesk.user;

import com.peopledesk.audit.AuditService;
import com.peopledesk.auth.AppUserDetails;
import com.peopledesk.auth.PasswordToken;
import com.peopledesk.auth.PasswordTokenService;
import com.peopledesk.common.BusinessException;
import com.peopledesk.employee.Employee;
import com.peopledesk.employee.EmployeeRepository;
import com.peopledesk.notification.Notifier;
import com.peopledesk.verification.ContactVerificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository users;
    private final EmployeeRepository employees;
    private final PasswordEncoder encoder;
    private final PasswordTokenService tokens;
    private final Notifier notifier;
    private final AuditService audit;
    private final ContactVerificationService verification;

    @Transactional(readOnly = true)
    public List<AppUser> list() {
        return users.findAllByOrderByUsernameAsc();
    }

    /** Creates the account with an unusable random password; the person sets their own via an emailed link. */
    @Transactional
    public AppUser create(UserCreateForm f, AppUserDetails actor) {
        Employee employee = null;
        if (f.getEmployeeId() != null) {
            employee = employees.findById(f.getEmployeeId())
                    .filter(Employee::isActive)
                    .orElseThrow(() -> new BusinessException("Choose an active employee."));
            if (users.findByEmployeeId(employee.getId()).isPresent()) {
                throw new BusinessException("That employee already has a login account.");
            }
        }
        if (f.getRole() != Role.ADMIN && employee == null) {
            throw new BusinessException("HR and Employee accounts must be linked to an employee profile.");
        }
        String email = employee != null ? employee.getEmail() : (f.getEmail() == null ? "" : f.getEmail().trim().toLowerCase());
        if (email.isBlank() || !email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw new BusinessException("A valid email address is required to send the set-password link.");
        }
        String username = f.getUsername().trim();
        if (users.existsByUsernameIgnoreCase(username)) throw new BusinessException("That username is already taken.");
        if (users.existsByEmailIgnoreCase(email)) throw new BusinessException("An account with that email already exists.");

        if (employee == null) verification.consume(actor.getId(), ContactVerificationService.Channel.EMAIL, email);

        AppUser u = new AppUser();
        u.setUsername(username);
        u.setEmail(email);
        u.setRole(f.getRole());
        u.setEmployee(employee);
        u.setEnabled(true);
        u.setMustChangePassword(true);
        u.setPasswordHash(encoder.encode(UUID.randomUUID() + UUID.randomUUID().toString()));
        users.save(u);

        String rawToken = tokens.create(u, PasswordToken.Purpose.SET_PASSWORD);
        audit.log("USER_CREATED", "User", u.getId(), "username " + username + ", role " + u.getRole());
        notifier.accountCreated(u, rawToken);
        return u;
    }

    @Transactional
    public void changeRole(Long id, Role role, AppUserDetails actor) {
        AppUser target = get(id);
        if (target.getId().equals(actor.getId())) throw new BusinessException("You cannot change your own role.");
        if (role != Role.ADMIN && target.getEmployee() == null) {
            throw new BusinessException("This account has no employee profile, so it can only be an Admin.");
        }
        Role old = target.getRole();
        target.setRole(role);
        audit.log("ROLE_CHANGED", "User", id, target.getUsername() + ": " + old + " to " + role);
    }

    @Transactional
    public void setEnabled(Long id, boolean enabled, AppUserDetails actor) {
        AppUser target = get(id);
        if (target.getId().equals(actor.getId())) throw new BusinessException("You cannot disable your own account.");
        target.setEnabled(enabled);
        audit.log(enabled ? "USER_ENABLED" : "USER_DISABLED", "User", id, target.getUsername());
    }

    @Transactional
    public void unlock(Long id) {
        AppUser target = get(id);
        target.setFailedAttempts(0);
        target.setLockedUntil(null);
        audit.log("USER_UNLOCKED", "User", id, target.getUsername());
    }

    @Transactional
    public void sendResetLink(Long id) {
        AppUser target = get(id);
        String raw = tokens.create(target, PasswordToken.Purpose.RESET);
        notifier.passwordReset(target, raw);
        audit.log("RESET_LINK_SENT", "User", id, target.getUsername());
    }

    private AppUser get(Long id) {
        return users.findById(id).orElseThrow(() -> new BusinessException("User not found."));
    }
}
