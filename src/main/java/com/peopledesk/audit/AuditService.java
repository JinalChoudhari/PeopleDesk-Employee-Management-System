package com.peopledesk.audit;

import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Writes the audit trail. Callers describe WHAT changed in plain words.
 * Never pass passwords, OTPs, tokens or API keys; a safety scrub below removes obvious ones anyway.
 */
@Service
@RequiredArgsConstructor
public class AuditService {

    private final ActivityLogRepository repository;

    @Transactional
    public void log(String action, String entityType, Long entityId, String details) {
        logAs(currentActor(), action, entityType, entityId, details);
    }

    @Transactional
    public void logAs(String actor, String action, String entityType, Long entityId, String details) {
        ActivityLog entry = new ActivityLog();
        entry.setActor(actor);
        entry.setAction(action);
        entry.setEntityType(entityType);
        entry.setEntityId(entityId);
        entry.setDetails(scrub(details));
        repository.save(entry);
    }

    private String currentActor() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !auth.isAuthenticated() || auth instanceof AnonymousAuthenticationToken) return "system";
        return auth.getName();
    }

    private String scrub(String text) {
        if (text == null) return null;
        String clean = text.replaceAll("(?i)(password|otp|token|secret|api[-_ ]?key)\\s*[=:]\\s*\\S+", "$1=***");
        return clean.length() > 500 ? clean.substring(0, 497) + "..." : clean;
    }
}
