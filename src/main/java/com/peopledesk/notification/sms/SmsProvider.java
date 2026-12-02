package com.peopledesk.notification.sms;

import com.peopledesk.notification.DeliveryResult;

import java.util.List;

/** Swap providers (MSG91, Twilio...) by adding another implementation of this interface. */
public interface SmsProvider {
    /**
     * @param mobile    digits with country code, e.g. 919876543210
     * @param eventType e.g. LEAVE_APPROVED (selects the approved template)
     * @param text      readable text (used by mock mode and by providers that send free text)
     * @param variables values for the template placeholders, in order (var1, var2...)
     */
    DeliveryResult send(String mobile, String eventType, String text, List<String> variables);
}
