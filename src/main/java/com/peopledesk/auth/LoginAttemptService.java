package com.peopledesk.auth;

import com.peopledesk.audit.AuditService;
import com.peopledesk.config.AppProperties;
import com.peopledesk.user.AppUser;
import com.peopledesk.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/** Counts wrong passwords per account and locks the account temporarily after too many. */
@Component
@RequiredArgsConstructor
public class LoginAttemptService {

    private final UserRepository users;
    private final AppProperties props;
    private final AuditService audit;

    @EventListener
    @Transactional
    public void onFailure(AuthenticationFailureBadCredentialsEvent event) {
        String identifier = String.valueOf(event.getAuthentication().getName()).trim();
        users.findByUsernameIgnoreCase(identifier)
                .or(() -> users.findByEmailIgnoreCase(identifier))
                .ifPresent(this::recordFailure);
    }

    @EventListener
    @Transactional
    public void onSuccess(AuthenticationSuccessEvent event) {
        if (event.getAuthentication().getPrincipal() instanceof AppUserDetails details) {
            users.findById(details.getId()).ifPresent(u -> {
                u.setFailedAttempts(0);
                u.setLockedUntil(null);
            });
        }
    }

    private void recordFailure(AppUser user) {
        int attempts = user.getFailedAttempts() + 1;
        if (attempts >= props.getSecurity().getMaxFailedAttempts()) {
            user.setLockedUntil(LocalDateTime.now().plusMinutes(props.getSecurity().getLockoutMinutes()));
            user.setFailedAttempts(0);
            audit.logAs("system", "ACCOUNT_LOCKED", "User", user.getId(),
                    user.getUsername() + " locked for " + props.getSecurity().getLockoutMinutes() + " minutes after repeated failed logins");
        } else {
            user.setFailedAttempts(attempts);
        }
    }
}
