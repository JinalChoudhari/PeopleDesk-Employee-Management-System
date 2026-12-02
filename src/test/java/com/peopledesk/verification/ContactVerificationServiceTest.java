package com.peopledesk.verification;

import com.peopledesk.audit.AuditService;
import com.peopledesk.common.BusinessException;
import com.peopledesk.notification.DeliveryResult;
import com.peopledesk.notification.DeliveryService;
import com.peopledesk.user.AppUser;
import com.peopledesk.user.UserRepository;
import com.peopledesk.verification.ContactVerificationService.Channel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ContactVerificationServiceTest {

    @Mock ContactVerificationRepository repository;
    @Mock UserRepository users;
    @Mock DeliveryService delivery;
    @Mock AuditService audit;

    PasswordEncoder encoder = new BCryptPasswordEncoder(4);
    ContactVerificationService service;
    AppUser actor;

    @BeforeEach
    void setUp() {
        service = new ContactVerificationService(repository, users, encoder, delivery, audit);
        actor = new AppUser();
        actor.setId(1L);
        actor.setUsername("admin");
    }

    private ContactVerification row(String code) {
        ContactVerification v = new ContactVerification();
        v.setRequestedBy(actor);
        v.setChannel("EMAIL");
        v.setTarget("asha@example.com");
        v.setCodeHash(encoder.encode(code));
        v.setExpiresAt(LocalDateTime.now().plusMinutes(10));
        v.setLastSentAt(LocalDateTime.now().minusMinutes(5));
        return v;
    }

    private void latest(ContactVerification v) {
        when(repository.findTopByRequestedByIdAndChannelAndTargetOrderByCreatedAtDesc(1L, "EMAIL", "asha@example.com"))
                .thenReturn(Optional.ofNullable(v));
    }

    @Test
    void invalidEmailAndMobileAreRejectedBeforeAnythingIsSent() {
        assertThrows(BusinessException.class, () -> service.send(1L, Channel.EMAIL, "not-an-email"));
        assertThrows(BusinessException.class, () -> service.send(1L, Channel.SMS, "12345"));
        verify(delivery, never()).sendEmail(anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void emailCodeIsSixDigitsSentToThatAddressAndStoredOnlyAsHash() {
        when(users.findById(1L)).thenReturn(Optional.of(actor));
        latest(null);
        when(delivery.sendEmail(anyString(), anyString(), anyString(), anyString())).thenReturn(new DeliveryResult("MOCK", "x"));

        service.send(1L, Channel.EMAIL, "  Asha@Example.com ");

        ArgumentCaptor<String> body = ArgumentCaptor.forClass(String.class);
        verify(delivery).sendEmail(eq("asha@example.com"), eq("VERIFY_EMAIL"), any(), body.capture());
        Matcher m = Pattern.compile("\\b(\\d{6})\\b").matcher(body.getValue());
        assertTrue(m.find());
        ArgumentCaptor<ContactVerification> saved = ArgumentCaptor.forClass(ContactVerification.class);
        verify(repository).save(saved.capture());
        assertTrue(encoder.matches(m.group(1), saved.getValue().getCodeHash()));
        assertFalse(saved.getValue().getCodeHash().contains(m.group(1)));
    }

    @Test
    void mobileCodeGoesBySms() {
        when(users.findById(1L)).thenReturn(Optional.of(actor));
        when(repository.findTopByRequestedByIdAndChannelAndTargetOrderByCreatedAtDesc(1L, "SMS", "9876543210")).thenReturn(Optional.empty());
        when(delivery.sendSmsToNumber(anyString(), anyString(), anyString(), anyList())).thenReturn(new DeliveryResult("MOCK", "x"));

        service.send(1L, Channel.SMS, "9876543210");

        verify(delivery).sendSmsToNumber(eq("9876543210"), eq("PHONE_OTP"), any(), anyList());
    }

    @Test
    void resendWithinCooldownIsRefused() {
        when(users.findById(1L)).thenReturn(Optional.of(actor));
        ContactVerification recent = row("123456");
        recent.setLastSentAt(LocalDateTime.now().minusSeconds(10));
        latest(recent);
        assertThrows(BusinessException.class, () -> service.send(1L, Channel.EMAIL, "asha@example.com"));
        verify(repository, never()).save(any());
    }

    @Test
    void rightCodeVerifiesWrongCodeCountsAttempts() {
        ContactVerification v = row("123456");
        latest(v);
        ContactVerificationService.Result wrong = service.verify(1L, Channel.EMAIL, "asha@example.com", "000000");
        assertFalse(wrong.ok());
        assertEquals(1, v.getAttempts());
        assertTrue(service.verify(1L, Channel.EMAIL, "asha@example.com", "123456").ok());
        assertTrue(v.isVerified());
    }

    @Test
    void expiredCodeFailsAndAttemptsAreLimited() {
        ContactVerification expired = row("123456");
        expired.setExpiresAt(LocalDateTime.now().minusSeconds(1));
        latest(expired);
        assertFalse(service.verify(1L, Channel.EMAIL, "asha@example.com", "123456").ok());

        ContactVerification locked = row("123456");
        locked.setAttempts(5);
        latest(locked);
        assertFalse(service.verify(1L, Channel.EMAIL, "asha@example.com", "123456").ok());
        assertFalse(locked.isVerified());
    }

    @Test
    void savingRequiresAVerifiedContactAndUsesItUp() {
        when(repository.findUsable(eq(1L), eq("EMAIL"), eq("asha@example.com"), any())).thenReturn(List.of());
        assertThrows(BusinessException.class, () -> service.consume(1L, Channel.EMAIL, "asha@example.com"));

        ContactVerification ok = row("123456");
        ok.setVerified(true);
        when(repository.findUsable(eq(1L), eq("EMAIL"), eq("asha@example.com"), any())).thenReturn(List.of(ok));
        service.consume(1L, Channel.EMAIL, "ASHA@example.com");
        assertTrue(ok.isConsumed());
    }
}
