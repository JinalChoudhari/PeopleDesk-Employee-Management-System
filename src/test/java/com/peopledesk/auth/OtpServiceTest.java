package com.peopledesk.auth;

import com.peopledesk.audit.AuditService;
import com.peopledesk.notification.DeliveryService;
import com.peopledesk.user.AppUser;
import com.peopledesk.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OtpServiceTest {

    @Mock OtpVerificationRepository repository;
    @Mock UserRepository users;
    @Mock DeliveryService delivery;
    @Mock AuditService audit;

    PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    OtpService service;
    OtpVerification stored;

    @BeforeEach
    void setUp() {
        service = new OtpService(repository, users, encoder, delivery, audit);
        AppUser user = new AppUser();
        user.setId(9L);
        user.setUsername("emp1");
        user.setEmail("emp1@example.com");
        stored = new OtpVerification();
        stored.setUser(user);
        stored.setCodeHash(encoder.encode("123456"));
        stored.setExpiresAt(LocalDateTime.now().plusMinutes(5));
        stored.setLastSentAt(LocalDateTime.now());
    }

    private void active() {
        when(repository.findTopByUserIdAndPurposeAndUsedFalseOrderByCreatedAtDesc(9L, OtpService.PURPOSE_LOGIN))
                .thenReturn(Optional.of(stored));
    }

    @Test
    void correctCodeWorksOnceOnly() {
        active();
        assertTrue(service.verify(9L, "123456").ok());
        assertTrue(stored.isUsed());          // single use: invalidated after success
    }

    @Test
    void wrongCodeCountsAttemptsThenLocks() {
        active();
        OtpService.Result first = service.verify(9L, "000000");
        assertEquals(OtpService.Outcome.INCORRECT, first.outcome());
        assertEquals(1, stored.getAttempts());
        for (int i = 0; i < 3; i++) service.verify(9L, "000000");
        assertEquals(OtpService.Outcome.LOCKED, service.verify(9L, "000000").outcome());
        assertTrue(stored.isUsed());
        assertEquals(OtpService.Outcome.LOCKED, service.verify(9L, "123456").outcome());   // even the right code is refused now
    }

    @Test
    void expiredCodeIsRejected() {
        stored.setExpiresAt(LocalDateTime.now().minusSeconds(1));
        active();
        assertEquals(OtpService.Outcome.EXPIRED, service.verify(9L, "123456").outcome());
    }

    @Test
    void noActiveCode() {
        when(repository.findTopByUserIdAndPurposeAndUsedFalseOrderByCreatedAtDesc(9L, OtpService.PURPOSE_LOGIN))
                .thenReturn(Optional.empty());
        assertEquals(OtpService.Outcome.NONE, service.verify(9L, "123456").outcome());
    }

    @Test
    void sentCodeIsSixDigitsAndStoredOnlyAsHash() {
        when(users.findById(9L)).thenReturn(Optional.of(stored.getUser()));
        when(repository.findTopByUserIdAndPurposeAndUsedFalseOrderByCreatedAtDesc(9L, OtpService.PURPOSE_LOGIN))
                .thenReturn(Optional.empty());

        service.send(9L);

        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(delivery).sendEmail(eq("emp1@example.com"), eq("LOGIN_OTP"), any(), body.capture());
        Matcher m = Pattern.compile("\\b(\\d{6})\\b").matcher(body.getValue());
        assertTrue(m.find());
        ArgumentCaptor<OtpVerification> saved = ArgumentCaptor.forClass(OtpVerification.class);
        verify(repository).save(saved.capture());
        assertTrue(encoder.matches(m.group(1), saved.getValue().getCodeHash()));
        assertFalse(saved.getValue().getCodeHash().contains(m.group(1)));
    }
}
