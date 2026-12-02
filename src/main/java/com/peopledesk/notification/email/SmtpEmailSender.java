package com.peopledesk.notification.email;

import com.peopledesk.config.AppProperties;
import com.peopledesk.notification.DeliveryResult;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/** Real email through your SMTP server (peopledesk.mail.mode=smtp; set MAIL_HOST, MAIL_PORT, MAIL_USERNAME, MAIL_PASSWORD). */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "peopledesk.mail.mode", havingValue = "smtp")
public class SmtpEmailSender implements EmailSender {

    private final JavaMailSender mailSender;
    private final AppProperties props;

    @Override
    public DeliveryResult send(String to, String subject, String body) {
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(props.getMail().getFrom());
        message.setTo(to);
        message.setSubject(subject);
        message.setText(body);
        mailSender.send(message);   // throws if the SMTP server rejects it
        return new DeliveryResult("SUBMITTED", "Accepted by SMTP server");
    }
}
