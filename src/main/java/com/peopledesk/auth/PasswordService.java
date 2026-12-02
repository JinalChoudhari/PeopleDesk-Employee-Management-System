package com.peopledesk.auth;

import com.peopledesk.audit.AuditService;
import com.peopledesk.common.BusinessException;
import com.peopledesk.common.PasswordRules;
import com.peopledesk.notification.NotificationService;
import com.peopledesk.notification.Notifier;
import com.peopledesk.user.AppUser;
import com.peopledesk.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class PasswordService {

    private final UserRepository users;
    private final PasswordTokenService tokens;
    private final PasswordEncoder encoder;
    private final Notifier notifier;
    private final NotificationService notifications;
    private final AuditService audit;

    /** Forgot-password. Behaves identically whether or not the account exists. */
    @Transactional
    public void requestReset(String identifier) {
        if (identifier == null || identifier.isBlank()) return;
        String id = identifier.trim();
        users.findByUsernameIgnoreCase(id).or(() -> users.findByEmailIgnoreCase(id))
                .filter(AppUser::isEnabled)
                .filter(u -> !tokens.issuedRecently(u.getId(), 60))   // 60 second resend cooldown
                .ifPresent(u -> {
                    String raw = tokens.create(u, PasswordToken.Purpose.RESET);
                    notifier.passwordReset(u, raw);
                    audit.logAs(u.getUsername(), "PASSWORD_RESET_REQUESTED", "User", u.getId(), "reset link issued");
                });
    }

    public boolean isTokenValid(String rawToken) {
        return tokens.findValid(rawToken).isPresent();
    }

    /** Used by both "set password" (new account) and "reset password" links. */
    @Transactional
    public void resetPassword(String rawToken, String newPassword) {
        PasswordRules.validate(newPassword);
        PasswordToken token = tokens.findValid(rawToken)
                .orElseThrow(() -> new BusinessException("This link is invalid or has expired. Please request a new one."));
        AppUser user = token.getUser();
        user.setPasswordHash(encoder.encode(newPassword));
        user.setMustChangePassword(false);
        user.setFailedAttempts(0);
        user.setLockedUntil(null);
        token.setUsed(true);
        audit.logAs(user.getUsername(), "PASSWORD_RESET_DONE", "User", user.getId(), "password set via link");
        notifications.create(user, "Password changed", "Your password was changed. If this wasn't you, contact your administrator.", null, null);
    }

    /** Signed-in user changing their own password. */
    @Transactional
    public void changePassword(AppUserDetails me, String current, String newPassword) {
        AppUser user = users.findById(me.getId()).orElseThrow(() -> new BusinessException("Account not found."));
        if (!encoder.matches(current == null ? "" : current, user.getPasswordHash())) {
            throw new BusinessException("Your current password is incorrect.");
        }
        PasswordRules.validate(newPassword);
        if (encoder.matches(newPassword, user.getPasswordHash())) {
            throw new BusinessException("The new password must be different from the current one.");
        }
        user.setPasswordHash(encoder.encode(newPassword));
        user.setMustChangePassword(false);
        me.setMustChangePassword(false);
        audit.log("PASSWORD_CHANGED", "User", user.getId(), "own password changed");
        notifications.create(user, "Password changed", "Your password was changed successfully.", null, null);
    }
}
