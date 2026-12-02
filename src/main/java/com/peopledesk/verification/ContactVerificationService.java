package com.peopledesk.verification;

import com.peopledesk.audit.AuditService;
import com.peopledesk.common.BusinessException;
import com.peopledesk.notification.DeliveryResult;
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
import java.util.List;

/**
 * Proves that a person really owns an email address (code sent by email) or a mobile number (code sent by SMS)
 * BEFORE it is saved on an employee or account.
 * Rules: 6-digit code, valid 10 minutes, 5 wrong attempts, 60 s resend cooldown, max 5 codes per address per hour,
 * max 20 codes per signed-in user per hour, a verified contact stays usable for 30 minutes and works for one save.
 */
@Service
@RequiredArgsConstructor
public class ContactVerificationService {

    public enum Channel { EMAIL, SMS }

    /** Result of checking a code. */
    public record Result(boolean ok, String message) {}

    static final int EXPIRY_MINUTES = 10;
    static final int MAX_ATTEMPTS = 5;
    static final int COOLDOWN_SECONDS = 60;
    static final int MAX_PER_TARGET_PER_HOUR = 5;
    static final int MAX_PER_USER_PER_HOUR = 20;
    static final int VERIFIED_VALID_MINUTES = 30;

    private final ContactVerificationRepository repository;
    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final DeliveryService delivery;
    private final AuditService audit;
    private final SecureRandom random = new SecureRandom();

    /** Emails are compared in lower case; mobile numbers as digits with an optional leading +. */
    public static String normalise(Channel channel, String raw) {
        String t = raw == null ? "" : raw.trim();
        return channel == Channel.EMAIL ? t.toLowerCase() : t;
    }

    public static void validateFormat(Channel channel, String target) {
        if (channel == Channel.EMAIL) {
            if (target.length() > 150 || !target.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]{2,}$")) {
                throw new BusinessException("Enter a valid email address.");
            }
        } else if (!target.matches("^\\+?[0-9]{10,15}$")) {
            throw new BusinessException("Enter a valid mobile number (10 to 15 digits).");
        }
    }

    /** Creates a code and sends it. Returns the delivery outcome so the page can say what happened. */
    @Transactional
    public DeliveryResult send(Long actorId, Channel channel, String rawTarget) {
        String target = normalise(channel, rawTarget);
        validateFormat(channel, target);
        AppUser actor = users.findById(actorId).orElseThrow(() -> new BusinessException("Account not found."));
        LocalDateTime now = LocalDateTime.now();

        repository.findTopByRequestedByIdAndChannelAndTargetOrderByCreatedAtDesc(actorId, channel.name(), target).ifPresent(last -> {
            long wait = COOLDOWN_SECONDS - Duration.between(last.getLastSentAt(), now).getSeconds();
            if (wait > 0) throw new BusinessException("Please wait " + wait + " seconds before requesting another code.");
        });
        if (repository.countByChannelAndTargetAndCreatedAtAfter(channel.name(), target, now.minusHours(1)) >= MAX_PER_TARGET_PER_HOUR) {
            throw new BusinessException("Too many codes were requested for this " + (channel == Channel.EMAIL ? "email address" : "number")
                    + ". Please try again in an hour.");
        }
        if (repository.countByRequestedByIdAndCreatedAtAfter(actorId, now.minusHours(1)) >= MAX_PER_USER_PER_HOUR) {
            throw new BusinessException("You have requested too many codes. Please try again later.");
        }

        String code = String.format("%06d", random.nextInt(1_000_000));
        ContactVerification v = new ContactVerification();
        v.setRequestedBy(actor);
        v.setChannel(channel.name());
        v.setTarget(target);
        v.setCodeHash(encoder.encode(code));
        v.setExpiresAt(now.plusMinutes(EXPIRY_MINUTES));
        v.setLastSentAt(now);
        repository.save(v);

        DeliveryResult result;
        if (channel == Channel.EMAIL) {
            result = delivery.sendEmail(target, "VERIFY_EMAIL", "Verify your email address for PeopleDesk",
                    "Your PeopleDesk email verification code is " + code + ".\nIt is valid for " + EXPIRY_MINUTES
                            + " minutes. If you did not expect this, you can ignore this email.");
        } else {
            result = delivery.sendSmsToNumber(target, "PHONE_OTP",
                    "Your PeopleDesk verification code is " + code + ". Valid for " + EXPIRY_MINUTES + " minutes.", List.of(code));
        }
        audit.log("CONTACT_CODE_SENT", "Verification", v.getId(), channel + " code sent (" + result.status() + ")");
        return result;
    }

    /** Wrong codes are returned (not thrown) so the attempt counter is still saved. */
    @Transactional
    public Result verify(Long actorId, Channel channel, String rawTarget, String code) {
        String target = normalise(channel, rawTarget);
        ContactVerification v = repository
                .findTopByRequestedByIdAndChannelAndTargetOrderByCreatedAtDesc(actorId, channel.name(), target).orElse(null);
        if (v == null) return new Result(false, "No code was sent to this address yet. Click \"Send code\" first.");
        if (v.isVerified()) {
            return v.isConsumed() ? new Result(false, "Please send a new code.") : new Result(true, "Verified.");
        }
        if (v.getExpiresAt().isBefore(LocalDateTime.now())) return new Result(false, "That code has expired. Please send a new one.");
        if (v.getAttempts() >= MAX_ATTEMPTS) return new Result(false, "Too many incorrect attempts. Please send a new code.");

        String clean = code == null ? "" : code.trim();
        if (!clean.matches("\\d{6}") || !encoder.matches(clean, v.getCodeHash())) {
            v.setAttempts(v.getAttempts() + 1);
            int left = MAX_ATTEMPTS - v.getAttempts();
            return left <= 0 ? new Result(false, "Too many incorrect attempts. Please send a new code.")
                             : new Result(false, "Incorrect code. " + left + " attempt(s) left.");
        }
        v.setVerified(true);
        v.setVerifiedAt(LocalDateTime.now());
        audit.log("CONTACT_VERIFIED", "Verification", v.getId(), channel + " ownership verified");
        return new Result(true, "Verified.");
    }

    @Transactional(readOnly = true)
    public boolean isVerified(Long actorId, Channel channel, String rawTarget) {
        return !usable(actorId, channel, normalise(channel, rawTarget)).isEmpty();
    }

    /** Called when saving: the contact must have been verified, and that proof is used up by this save. */
    @Transactional
    public void consume(Long actorId, Channel channel, String rawTarget) {
        List<ContactVerification> list = usable(actorId, channel, normalise(channel, rawTarget));
        if (list.isEmpty()) {
            throw new BusinessException("Please verify the " + (channel == Channel.EMAIL ? "email address" : "mobile number")
                    + " with the code we send to it before saving.");
        }
        list.get(0).setConsumed(true);
    }

    private List<ContactVerification> usable(Long actorId, Channel channel, String target) {
        return repository.findUsable(actorId, channel.name(), target, LocalDateTime.now().minusMinutes(VERIFIED_VALID_MINUTES));
    }
}
