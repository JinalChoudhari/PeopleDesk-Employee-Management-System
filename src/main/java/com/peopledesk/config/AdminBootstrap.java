package com.peopledesk.config;

import com.peopledesk.common.BusinessException;
import com.peopledesk.common.PasswordRules;
import com.peopledesk.user.AppUser;
import com.peopledesk.user.Role;
import com.peopledesk.user.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Creates the very first Admin from environment variables, only when no Admin exists yet.
 * The password is stored BCrypt-hashed and must be changed at first login.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminBootstrap implements ApplicationRunner {

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final AppProperties props;

    @Override
    public void run(ApplicationArguments args) {
        if (users.countByRole(Role.ADMIN) > 0) return;

        AppProperties.Admin cfg = props.getAdmin();
        if (cfg.getUsername().isBlank() || cfg.getEmail().isBlank() || cfg.getPassword().isBlank()) {
            log.warn("No Admin account exists. Set PEOPLEDESK_ADMIN_USER, PEOPLEDESK_ADMIN_EMAIL and "
                    + "PEOPLEDESK_ADMIN_PASSWORD, then restart, to create the first Admin.");
            return;
        }
        try {
            PasswordRules.validate(cfg.getPassword());
        } catch (BusinessException ex) {
            log.error("PEOPLEDESK_ADMIN_PASSWORD is too weak: {}", ex.getMessage());
            return;
        }
        AppUser admin = new AppUser();
        admin.setUsername(cfg.getUsername().trim());
        admin.setEmail(cfg.getEmail().trim().toLowerCase());
        admin.setPasswordHash(encoder.encode(cfg.getPassword()));
        admin.setRole(Role.ADMIN);
        admin.setEnabled(true);
        admin.setMustChangePassword(true);
        users.save(admin);
        log.info("First Admin account '{}' created. It must change its password at first login.", admin.getUsername());
    }
}
