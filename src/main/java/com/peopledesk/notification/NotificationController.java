package com.peopledesk.notification;

import com.peopledesk.auth.AppUserDetails;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/notifications")
@RequiredArgsConstructor
public class NotificationController {

    private final NotificationService service;

    @GetMapping
    public String list(@RequestParam(defaultValue = "0") int page, @AuthenticationPrincipal AppUserDetails me, Model model) {
        model.addAttribute("page", service.page(me.getId(), page));
        model.addAttribute("pagerUrl", "/notifications?");
        return "notifications/list";
    }

    @PostMapping("/{id}/open")
    public String open(@PathVariable Long id, @AuthenticationPrincipal AppUserDetails me) {
        return "redirect:" + service.open(id, me.getId());
    }

    @PostMapping("/read-all")
    public String readAll(@AuthenticationPrincipal AppUserDetails me) {
        service.markAllRead(me.getId());
        return "redirect:/notifications";
    }
}
