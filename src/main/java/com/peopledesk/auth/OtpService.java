package com.peopledesk.auth;

import com.peopledesk.audit.AuditService;
import com.peopledesk.common.BusinessException;
import com.peopledesk.notification.DeliveryService;
import com.peopledesk.user.AppUser;
import com.peopledesk.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;

/**
 * Email one-time codes for the optional second login step.
 * Rules: 6 digits, valid 5 minutes, single use, 60 second resend cooldown, 5 wrong attempts max.
 * The code itself is never stored or logged (except in the console email of development mail mode).
 */
@Service
@RequiredArgsConstructor
public class OtpService {

    public static final String PURPOSE_LOGIN = "LOGIN";
    static final int EXPIRY_MINUTES = 5;
    static final int MAX_ATTEMPTS = 5;
    static final int COOLDOWN_SECONDS = 60;

    public enum Outcome { OK, INCORRECT, EXPIRED, LOCKED, NONE }

    /** Result of a check. (Returned, not thrown, so a wrong-attempt counter is still saved.) */
    public record Result(Outcome outcome, String message) {
        public boolean ok() { return outcome == Outcome.OK; }
    }

    private final OtpVerificationRepository repository;
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final DeliveryService delivery;
    private final AuditService audit;
    private final SecureRandom random = new SecureRandom();

    /** Creates and emails a new code. Throws if a code was sent less than 60 seconds ago. */
    @Transactional
    public void send(Long userId) {
        AppUser user = users.findById(userId).orElseThrow(() -> new BusinessException("Account not found."));
        LocalDateTime now = LocalDateTime.now();

        repository.findTopByUserIdAndPurposeAndUsedFalseOrderByCreatedAtDesc(userId, PURPOSE_LOGIN).ifPresent(last -> {
            long wait = COOLDOWN_SECONDS - Duration.between(last.getLastSentAt(), now).getSeconds();
            if (wait > 0) throw new BusinessException("Please wait " + wait + " seconds before requesting another code.");
        });
        repository.findByUserIdAndPurposeAndUsedFalse(userId, PURPOSE_LOGIN).forEach(o -> o.setUsed(true));

        String code = String.format("%06d", random.nextInt(1_000_000));
        OtpVerification otp = new OtpVerification();
        otp.setUser(user);
        otp.setPurpose(PURPOSE_LOGIN);
        otp.setCodeHash(encoder.encode(code));
        otp.setExpiresAt(now.plusMinutes(EXPIRY_MINUTES));
        otp.setLastSentAt(now);
        repository.save(otp);

        delivery.sendEmail(user.getEmail(), "LOGIN_OTP", "Your PeopleDesk verification code",
                "Your verification code is " + code + ".\nIt is valid for " + EXPIRY_MINUTES
                        + " minutes and can be used once. If you did not try to sign in, please change your password.");
        audit.logAs(user.getUsername(), "LOGIN_OTP_SENT", "User", userId, "verification code emailed");
    }

    @Transactional
    public Result verify(Long userId, String code) {
        OtpVerification otp = repository.findTopByUserIdAndPurposeAndUsedFalseOrderByCreatedAtDesc(userId, PURPOSE_LOGIN).orElse(null);
        if (otp == null) return new Result(Outcome.NONE, "There is no active code. Please request a new one.");
        if (otp.getExpiresAt().isBefore(LocalDateTime.now())) {
            otp.setUsed(true);
            return new Result(Outcome.EXPIRED, "That code has expired. Please request a new one.");
        }
        if (otp.getAttempts() >= MAX_ATTEMPTS) {
            otp.setUsed(true);
            return new Result(Outcome.LOCKED, "Too many incorrect attempts. Please request a new code.");
        }
        String clean = code == null ? "" : code.trim();
        if (!clean.matches("\\d{6}") || !encoder.matches(clean, otp.getCodeHash())) {
            otp.setAttempts(otp.getAttempts() + 1);
            int left = MAX_ATTEMPTS - otp.getAttempts();
            if (left <= 0) {
                otp.setUsed(true);
                return new Result(Outcome.LOCKED, "Too many incorrect attempts. Please request a new code.");
            }
            return new Result(Outcome.INCORRECT, "Incorrect code. " + left + " attempt(s) left.");
        }
        otp.setUsed(true);   // single use: invalidated after success
        audit.logAs(otp.getUser().getUsername(), "LOGIN_OTP_VERIFIED", "User", userId, "second step passed");
        return new Result(Outcome.OK, "Verified.");
    }
}
