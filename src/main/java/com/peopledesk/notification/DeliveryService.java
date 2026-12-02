package com.peopledesk.notification;

import com.peopledesk.employee.Employee;
import com.peopledesk.notification.email.EmailSender;
import com.peopledesk.notification.sms.SmsProvider;
import com.peopledesk.settings.SettingsService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

/** Sends SMS / email through the configured provider and records every attempt in notification_logs. */
@Slf4j
@Service
@RequiredArgsConstructor
public class DeliveryService {

    private final SmsProvider smsProvider;
    private final EmailSender emailSender;
    private final NotificationLogRepository logs;
    private final SettingsService settings;

    /** @param settingKey optional preference key (e.g. "sms_leave"); if that preference is off, nothing is sent. */
    public void sendSms(Employee employee, String eventType, String text, List<String> variables, String settingKey) {
        if (employee == null || employee.getMobile() == null || employee.getMobile().isBlank()) return;
        if (settingKey != null && !settings.getBool(settingKey, true)) return;
        String mobile = normalise(employee.getMobile());
        DeliveryResult result;
        try {
            result = smsProvider.send(mobile, eventType, text, variables);
        } catch (RuntimeException ex) {
            result = new DeliveryResult("FAILED", ex.getClass().getSimpleName() + ": " + ex.getMessage());
            log.warn("SMS failed for event {}: {}", eventType, ex.getMessage());
        }
        record("SMS", mobile, eventType, result);
    }

    public DeliveryResult sendEmail(String to, String eventType, String subject, String body) {
        DeliveryResult result;
        try {
            result = emailSender.send(to, subject, body);
        } catch (RuntimeException ex) {
            result = new DeliveryResult("FAILED", ex.getClass().getSimpleName() + ": " + ex.getMessage());
            log.warn("Email failed for event {}: {}", eventType, ex.getMessage());
        }
        record("EMAIL", to, eventType, result);
        return result;
    }

    /** SMS to a number that is not (yet) an employee, e.g. a verification code. */
    public DeliveryResult sendSmsToNumber(String mobile, String eventType, String text, List<String> variables) {
        String number = normalise(mobile);
        DeliveryResult result;
        try {
            result = smsProvider.send(number, eventType, text, variables);
        } catch (RuntimeException ex) {
            result = new DeliveryResult("FAILED", ex.getClass().getSimpleName() + ": " + ex.getMessage());
            log.warn("SMS failed for event {}: {}", eventType, ex.getMessage());
        }
        record("SMS", number, eventType, result);
        return result;
    }

    private void record(String channel, String recipient, String eventType, DeliveryResult result) {
        NotificationLog entry = new NotificationLog();
        entry.setChannel(channel);
        entry.setRecipient(recipient);
        entry.setEventType(eventType);
        entry.setStatus(result.status());
        String response = result.response();
        entry.setProviderResponse(response != null && response.length() > 500 ? response.substring(0, 497) + "..." : response);
        logs.save(entry);
    }

    /** 10-digit Indian numbers get the 91 prefix; leading + is removed. */
    private String normalise(String mobile) {
        String digits = mobile.replaceAll("[^0-9]", "");
        return digits.length() == 10 ? "91" + digits : digits;
    }
}
