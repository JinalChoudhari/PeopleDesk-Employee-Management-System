package com.peopledesk.department;

import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/departments")
@PreAuthorize("hasAnyRole('ADMIN','HR')")
@RequiredArgsConstructor
public class DepartmentController {

    private final DepartmentService service;

    @GetMapping
    public String list(Model model) {
        model.addAttribute("rows", service.rows());
        return "departments/list";
    }

    @PostMapping
    @PreAuthorize("hasRole('ADMIN')")
    public String create(@RequestParam String name, RedirectAttributes ra) {
        service.create(name);
        ra.addFlashAttribute("success", "Department added.");
        return "redirect:/departments";
    }

    @PostMapping("/{id}/rename")
    @PreAuthorize("hasRole('ADMIN')")
    public String rename(@PathVariable Long id, @RequestParam String name, RedirectAttributes ra) {
        service.rename(id, name);
        ra.addFlashAttribute("success", "Department renamed.");
        return "redirect:/departments";
    }

    @PostMapping("/{id}/active")
    @PreAuthorize("hasRole('ADMIN')")
    public String active(@PathVariable Long id, @RequestParam boolean active, RedirectAttributes ra) {
        service.setActive(id, active);
        ra.addFlashAttribute("success", active ? "Department activated." : "Department deactivated.");
        return "redirect:/departments";
    }
}
