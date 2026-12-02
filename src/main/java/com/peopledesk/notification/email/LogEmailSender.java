package com.peopledesk.notification.email;

import com.peopledesk.notification.DeliveryResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Development mode (peopledesk.mail.mode=log): the email is printed to the console only,
 * so you can copy set-password links while testing. Never use in production.
 */
@Slf4j
@Component
@ConditionalOnProperty(name = "peopledesk.mail.mode", havingValue = "log", matchIfMissing = true)
public class LogEmailSender implements EmailSender {

    @Override
    public DeliveryResult send(String to, String subject, String body) {
        log.info("\n===== [EMAIL - DEV MODE, NOT SENT] =====\nTo: {}\nSubject: {}\n\n{}\n========================================", to, subject, body);
        return new DeliveryResult("MOCK", "Test mode: email printed to console only");
    }
}
