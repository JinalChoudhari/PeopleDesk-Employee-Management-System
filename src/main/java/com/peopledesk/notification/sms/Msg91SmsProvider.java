package com.peopledesk.notification.sms;

import com.peopledesk.config.AppProperties;
import com.peopledesk.notification.DeliveryResult;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Live SMS through the MSG91 "Flow" API (peopledesk.sms.mode=msg91).
 * Needs: MSG91_AUTH_KEY, and one DLT-approved template id per event (MSG91_TEMPLATE_*).
 * In each template, use ##var1##, ##var2##... as placeholders (see docs/sms-email-setup.md).
 */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "peopledesk.sms.mode", havingValue = "msg91")
public class Msg91SmsProvider implements SmsProvider {

    private final AppProperties props;
    private final RestClient client = RestClient.create();

    @Override
    public DeliveryResult send(String mobile, String eventType, String text, List<String> variables) {
        AppProperties.Msg91 cfg = props.getSms().getMsg91();
        if (cfg.getAuthKey().isBlank()) return new DeliveryResult("FAILED", "MSG91_AUTH_KEY is not configured");

        String templateId = cfg.getTemplates().get(eventType.toLowerCase().replace('_', '-'));
        if (templateId == null || templateId.isBlank()) {
            return new DeliveryResult("FAILED", "No MSG91 template configured for " + eventType);
        }
        Map<String, Object> recipient = new LinkedHashMap<>();
        recipient.put("mobiles", mobile);
        for (int i = 0; i < variables.size(); i++) recipient.put("var" + (i + 1), variables.get(i));

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("template_id", templateId);
        body.put("short_url", "0");
        body.put("recipients", List.of(recipient));

        String response = client.post().uri(cfg.getBaseUrl())
                .header("authkey", cfg.getAuthKey())
                .contentType(MediaType.APPLICATION_JSON)
                .body(body)
                .retrieve()
                .body(String.class);
        // A 2xx answer means MSG91 accepted the request - not that the handset received it.
        return new DeliveryResult("SUBMITTED", response);
    }
}
