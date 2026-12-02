package com.peopledesk.auth;

import com.peopledesk.config.AppProperties;
import com.peopledesk.user.AppUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

/** Creates and checks single-use, time-limited links. Only a SHA-256 hash of each token is stored. */
@Service
@RequiredArgsConstructor
public class PasswordTokenService {

    private final PasswordTokenRepository repository;
    private final AppProperties props;
    private final SecureRandom random = new SecureRandom();

    /** Returns the raw token (to put in the email). Any older unused tokens for the user stop working. */
    @Transactional
    public String create(AppUser user, PasswordToken.Purpose purpose) {
        repository.findByUserIdAndUsedFalse(user.getId()).forEach(t -> t.setUsed(true));

        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        String raw = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);

        PasswordToken token = new PasswordToken();
        token.setUser(user);
        token.setTokenHash(hash(raw));
        token.setPurpose(purpose);
        token.setExpiresAt(purpose == PasswordToken.Purpose.SET_PASSWORD
                ? LocalDateTime.now().plusHours(props.getSecurity().getSetPasswordHours())
                : LocalDateTime.now().plusMinutes(props.getSecurity().getResetTokenMinutes()));
        repository.save(token);
        return raw;
    }

    @Transactional(readOnly = true)
    public Optional<PasswordToken> findValid(String raw) {
        if (raw == null || raw.isBlank()) return Optional.empty();
        return repository.findByTokenHash(hash(raw))
                .filter(t -> !t.isUsed() && t.getExpiresAt().isAfter(LocalDateTime.now()));
    }

    /** True if a link was issued to this user in the last N seconds (resend cooldown). */
    @Transactional(readOnly = true)
    public boolean issuedRecently(Long userId, int seconds) {
        return repository.existsByUserIdAndCreatedAtAfter(userId, LocalDateTime.now().minusSeconds(seconds));
    }

    static String hash(String raw) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(raw.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
