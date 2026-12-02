package com.peopledesk.user;

import com.peopledesk.auth.AppUserDetails;
import com.peopledesk.common.BusinessException;
import com.peopledesk.employee.EmployeeRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/users")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class UserController {

    private final UserService service;
    private final EmployeeRepository employees;

    @GetMapping
    public String list(Model model) {
        model.addAttribute("users", service.list());
        model.addAttribute("roles", Role.values());
        return "users/list";
    }

    @GetMapping("/new")
    public String form(Model model) {
        model.addAttribute("form", new UserCreateForm());
        prepare(model);
        return "users/form";
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("form") UserCreateForm form, BindingResult result,
                         @AuthenticationPrincipal AppUserDetails me, Model model, RedirectAttributes ra) {
        if (!result.hasErrors()) {
            try {
                service.create(form, me);
                ra.addFlashAttribute("success", "Account created. A set-password link has been sent to the user's email.");
                return "redirect:/users";
            } catch (BusinessException ex) {
                model.addAttribute("error", ex.getMessage());
            }
        }
        prepare(model);
        return "users/form";
    }

    @PostMapping("/{id}/role")
    public String role(@PathVariable Long id, @RequestParam Role role,
                       @AuthenticationPrincipal AppUserDetails me, RedirectAttributes ra) {
        service.changeRole(id, role, me);
        ra.addFlashAttribute("success", "Role updated.");
        return "redirect:/users";
    }

    @PostMapping("/{id}/enabled")
    public String enabled(@PathVariable Long id, @RequestParam boolean enabled,
                          @AuthenticationPrincipal AppUserDetails me, RedirectAttributes ra) {
        service.setEnabled(id, enabled, me);
        ra.addFlashAttribute("success", enabled ? "Account enabled." : "Account disabled.");
        return "redirect:/users";
    }

    @PostMapping("/{id}/unlock")
    public String unlock(@PathVariable Long id, RedirectAttributes ra) {
        service.unlock(id);
        ra.addFlashAttribute("success", "Account unlocked.");
        return "redirect:/users";
    }

    @PostMapping("/{id}/reset-link")
    public String resetLink(@PathVariable Long id, RedirectAttributes ra) {
        service.sendResetLink(id);
        ra.addFlashAttribute("success", "A password reset link has been sent to the user's email.");
        return "redirect:/users";
    }

    private void prepare(Model model) {
        model.addAttribute("roles", Role.values());
        model.addAttribute("employeesWithoutAccount", employees.findActiveWithoutAccount());
    }
}
