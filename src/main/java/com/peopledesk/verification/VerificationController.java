package com.peopledesk.verification;

import com.peopledesk.auth.AppUserDetails;
import com.peopledesk.common.BusinessException;
import com.peopledesk.notification.DeliveryResult;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/** Small JSON endpoints used by the "Send code / Verify" buttons on forms. CSRF-protected like every other POST. */
@RestController
@RequestMapping("/verify")
@RequiredArgsConstructor
public class VerificationController {

    private final ContactVerificationService service;

    @PostMapping("/send")
    public Map<String, Object> send(@RequestParam ContactVerificationService.Channel channel, @RequestParam String target,
                                    @AuthenticationPrincipal AppUserDetails me) {
        try {
            DeliveryResult r = service.send(me.getId(), channel, target);
            String where = channel == ContactVerificationService.Channel.EMAIL ? "email" : "SMS";
            return switch (r.status()) {
                case "FAILED" -> Map.of("ok", false, "message", "The code could not be sent by " + where
                        + ". Check the email/SMS settings and try again.");
                case "MOCK" -> Map.of("ok", true, "message", "Test mode: no real " + where
                        + " was sent. The code is printed in the application console.");
                default -> Map.of("ok", true, "message", "A 6-digit code was sent by " + where + ". It is valid for 10 minutes.");
            };
        } catch (BusinessException ex) {
            return Map.of("ok", false, "message", ex.getMessage());
        }
    }

    @PostMapping("/check")
    public Map<String, Object> check(@RequestParam ContactVerificationService.Channel channel, @RequestParam String target,
                                     @RequestParam String code, @AuthenticationPrincipal AppUserDetails me) {
        ContactVerificationService.Result r = service.verify(me.getId(), channel, target, code);
        return Map.of("ok", r.ok(), "message", r.message());
    }

    /** Lets a re-displayed form (after a validation error) remember that a value was already verified. */
    @PostMapping("/status")
    public Map<String, Object> status(@RequestParam ContactVerificationService.Channel channel, @RequestParam String target,
                                      @AuthenticationPrincipal AppUserDetails me) {
        return Map.of("verified", service.isVerified(me.getId(), channel, target));
    }
}
