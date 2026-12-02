package com.peopledesk.leave;

import com.peopledesk.auth.AppUserDetails;
import com.peopledesk.common.BusinessException;
import com.peopledesk.common.PageUrl;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;

@Controller
@RequestMapping("/leave")
@RequiredArgsConstructor
public class LeaveController {

    private final LeaveService service;

    // ------------------------------------------------------ my leave

    @GetMapping
    public String mine(@RequestParam(required = false) LeaveStatus status,
                       @RequestParam(required = false) LeaveType type,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                       @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                       @RequestParam(defaultValue = "0") int page,
                       @AuthenticationPrincipal AppUserDetails me, Model model) {
        model.addAttribute("hasProfile", me.getEmployeeId() != null);
        if (me.getEmployeeId() != null) {
            model.addAttribute("page", service.search(me.getEmployeeId(), status, type, from, to, page));
            model.addAttribute("balances", service.balances(me.getEmployeeId()));
        }
        filters(model, status, type, from, to);
        model.addAttribute("pagerUrl", PageUrl.build("/leave", "status", status, "type", type, "from", from, "to", to));
        return "leave/my";
    }

    @GetMapping("/apply")
    public String applyForm(@AuthenticationPrincipal AppUserDetails me, Model model) {
        if (me.getEmployeeId() == null) throw new BusinessException("Your account is not linked to an employee profile.");
        model.addAttribute("form", new LeaveForm());
        model.addAttribute("types", LeaveType.values());
        model.addAttribute("balances", service.balances(me.getEmployeeId()));
        return "leave/apply";
    }

    @PostMapping("/apply")
    public String apply(@Valid @ModelAttribute("form") LeaveForm form, BindingResult result,
                        @AuthenticationPrincipal AppUserDetails me, Model model, RedirectAttributes ra) {
        if (!result.hasErrors()) {
            try {
                service.apply(me, form);
                ra.addFlashAttribute("success", "Leave request submitted. You will be notified when it is decided.");
                return "redirect:/leave";
            } catch (BusinessException ex) {
                model.addAttribute("error", ex.getMessage());
            }
        }
        model.addAttribute("types", LeaveType.values());
        if (me.getEmployeeId() != null) model.addAttribute("balances", service.balances(me.getEmployeeId()));
        return "leave/apply";
    }

    @PostMapping("/{id}/cancel")
    public String cancel(@PathVariable Long id, @AuthenticationPrincipal AppUserDetails me, RedirectAttributes ra) {
        service.cancel(id, me);
        ra.addFlashAttribute("success", "Leave request cancelled.");
        return "redirect:/leave";
    }

    // ------------------------------------------------------ HR / Admin

    @GetMapping("/manage")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public String manage(@RequestParam(required = false) LeaveStatus status,
                         @RequestParam(required = false) LeaveType type,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                         @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                         @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("page", service.search(null, status, type, from, to, page));
        filters(model, status, type, from, to);
        model.addAttribute("pagerUrl", PageUrl.build("/leave/manage", "status", status, "type", type, "from", from, "to", to));
        return "leave/manage";
    }

    @PostMapping("/{id}/decision")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public String decide(@PathVariable Long id, @RequestParam String action,
                         @RequestParam(required = false) String comment,
                         @AuthenticationPrincipal AppUserDetails me, RedirectAttributes ra) {
        boolean approve = "approve".equals(action);
        service.decide(id, approve, comment, me);
        ra.addFlashAttribute("success", approve ? "Leave approved. The employee has been notified." : "Leave rejected. The employee has been notified.");
        return "redirect:/leave/manage?status=PENDING";
    }

    private void filters(Model model, LeaveStatus status, LeaveType type, LocalDate from, LocalDate to) {
        model.addAttribute("status", status);
        model.addAttribute("type", type);
        model.addAttribute("from", from);
        model.addAttribute("to", to);
        model.addAttribute("statuses", LeaveStatus.values());
        model.addAttribute("types", LeaveType.values());
    }
}
