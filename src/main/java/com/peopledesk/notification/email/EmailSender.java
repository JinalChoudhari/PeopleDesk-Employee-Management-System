package com.peopledesk.notification.email;

import com.peopledesk.notification.DeliveryResult;

public interface EmailSender {
    DeliveryResult send(String to, String subject, String body);
}
