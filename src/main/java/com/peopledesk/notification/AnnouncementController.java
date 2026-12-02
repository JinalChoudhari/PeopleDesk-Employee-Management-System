package com.peopledesk.notification;

import com.peopledesk.auth.AppUserDetails;
import com.peopledesk.common.PageUrl;
import com.peopledesk.department.DepartmentRepository;
import com.peopledesk.employee.EmployeeRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/announcements")
@RequiredArgsConstructor
public class AnnouncementController {

    private final AnnouncementService service;
    private final DepartmentRepository departments;
    private final EmployeeRepository employees;

    @GetMapping
    public String list(@RequestParam(defaultValue = "0") int page, @AuthenticationPrincipal AppUserDetails me, Model model) {
        model.addAttribute("page", service.visibleTo(me, deptOf(me), page));
        model.addAttribute("pagerUrl", PageUrl.build("/announcements"));
        return "announcements/list";
    }

    @GetMapping("/new")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public String form(Model model) {
        model.addAttribute("departments", departments.findByActiveTrueOrderByNameAsc());
        return "announcements/form";
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public String publish(@RequestParam String title, @RequestParam String message,
                          @RequestParam(required = false) Long departmentId,
                          @RequestParam(defaultValue = "false") boolean sendSms,
                          @AuthenticationPrincipal AppUserDetails me, RedirectAttributes ra) {
        service.publish(title, message, departmentId, sendSms, me);
        ra.addFlashAttribute("success", "Announcement published.");
        return "redirect:/announcements";
    }

    private Long deptOf(AppUserDetails me) {
        if (me.getEmployeeId() == null) return null;
        return employees.findById(me.getEmployeeId()).map(e -> e.getDepartment().getId()).orElse(null);
    }
}
