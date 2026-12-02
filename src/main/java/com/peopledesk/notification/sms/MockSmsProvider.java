package com.peopledesk.notification.sms;

import com.peopledesk.notification.DeliveryResult;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.List;

/** Default (peopledesk.sms.mode=mock): nothing is sent; the text is printed to the console. */
@Slf4j
@Component
@ConditionalOnProperty(name = "peopledesk.sms.mode", havingValue = "mock", matchIfMissing = true)
public class MockSmsProvider implements SmsProvider {

    @Override
    public DeliveryResult send(String mobile, String eventType, String text, List<String> variables) {
        log.info("[SMS MOCK] to={} event={} text={}", mobile, eventType, text);
        return new DeliveryResult("MOCK", "Test mode: SMS not sent");
    }
}
