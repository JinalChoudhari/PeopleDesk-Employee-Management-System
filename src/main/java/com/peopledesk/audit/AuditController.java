package com.peopledesk.audit;

import com.peopledesk.common.PageUrl;
import com.peopledesk.notification.NotificationLogRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Admin-only: the audit trail and the SMS/email delivery log. */
@Controller
@RequestMapping("/audit")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AuditController {

    private final ActivityLogRepository logs;
    private final NotificationLogRepository deliveries;

    @GetMapping
    public String list(@RequestParam(required = false) String action, @RequestParam(required = false) String actor,
                       @RequestParam(defaultValue = "0") int page, Model model) {
        String a = (action == null || action.isBlank()) ? null : action;
        String who = (actor == null || actor.isBlank()) ? null : "%" + actor.trim().toLowerCase() + "%";
        model.addAttribute("page", logs.search(a, who, PageRequest.of(Math.max(page, 0), 20)));
        model.addAttribute("actions", logs.distinctActions());
        model.addAttribute("action", a);
        model.addAttribute("actor", actor);
        model.addAttribute("pagerUrl", PageUrl.build("/audit", "action", a, "actor", actor));
        return "audit/logs";
    }

    @GetMapping("/deliveries")
    public String deliveries(@RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("page", deliveries.findAllByOrderByCreatedAtDesc(PageRequest.of(Math.max(page, 0), 20)));
        model.addAttribute("pagerUrl", "/audit/deliveries?");
        return "audit/deliveries";
    }
}
