package com.peopledesk.employee;

import com.peopledesk.auth.AppUserDetails;
import com.peopledesk.common.BusinessException;
import com.peopledesk.common.PageUrl;
import com.peopledesk.department.DepartmentRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/employees")
@PreAuthorize("hasAnyRole('ADMIN','HR')")
@RequiredArgsConstructor
public class EmployeeController {

    private final EmployeeService service;
    private final DepartmentRepository departments;
    private final EmployeeRepository employees;

    @GetMapping
    public String list(@RequestParam(required = false) String q,
                       @RequestParam(required = false) Long departmentId,
                       @RequestParam(required = false) String designation,
                       @RequestParam(required = false) EmploymentStatus status,
                       @RequestParam(defaultValue = "0") int page, Model model) {
        Page<Employee> result = service.search(q, departmentId, designation, status, page);
        model.addAttribute("page", result);
        model.addAttribute("departments", departments.findAllByOrderByNameAsc());
        model.addAttribute("statuses", EmploymentStatus.values());
        model.addAttribute("q", q);
        model.addAttribute("departmentId", departmentId);
        model.addAttribute("designation", designation);
        model.addAttribute("status", status);
        model.addAttribute("pagerUrl", PageUrl.build("/employees", "q", q, "departmentId", departmentId,
                "designation", designation, "status", status));
        return "employees/list";
    }

    @GetMapping("/new")
    public String newForm(Model model) {
        model.addAttribute("form", new EmployeeForm());
        model.addAttribute("editing", false);
        prepareForm(model, null);
        return "employees/form";
    }

    @PostMapping
    public String create(@Valid @ModelAttribute("form") EmployeeForm form, BindingResult result,
                         @RequestParam(value = "photo", required = false) MultipartFile photo,
                         @AuthenticationPrincipal AppUserDetails me, Model model, RedirectAttributes ra) {
        if (!result.hasErrors()) {
            try {
                Employee e = service.create(form, photo, me);
                ra.addFlashAttribute("success", "Employee " + e.getEmployeeCode() + " created.");
                return "redirect:/employees/" + e.getId();
            } catch (BusinessException ex) {
                model.addAttribute("error", ex.getMessage());
            }
        }
        model.addAttribute("editing", false);
        prepareForm(model, null);
        return "employees/form";
    }

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, Model model) {
        Employee e = service.get(id);
        model.addAttribute("employee", e);
        model.addAttribute("account", service.accountOf(id));
        return "employees/detail";
    }

    @GetMapping("/{id}/edit")
    public String editForm(@PathVariable Long id, @AuthenticationPrincipal AppUserDetails me, Model model) {
        Employee e = service.get(id);
        service.checkCanEdit(e, me);
        model.addAttribute("form", EmployeeForm.from(e));
        model.addAttribute("employee", e);
        model.addAttribute("editing", true);
        prepareForm(model, id);
        return "employees/form";
    }

    @PostMapping("/{id}")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("form") EmployeeForm form, BindingResult result,
                         @RequestParam(value = "photo", required = false) MultipartFile photo,
                         @AuthenticationPrincipal AppUserDetails me, Model model, RedirectAttributes ra) {
        if (!result.hasErrors()) {
            try {
                service.update(id, form, photo, me);
                ra.addFlashAttribute("success", "Employee updated.");
                return "redirect:/employees/" + id;
            } catch (BusinessException ex) {
                model.addAttribute("error", ex.getMessage());
            }
        }
        Employee e = service.get(id);
        form.setEmployeeCode(e.getEmployeeCode());
        model.addAttribute("employee", e);
        model.addAttribute("editing", true);
        prepareForm(model, id);
        return "employees/form";
    }

    @PostMapping("/{id}/deactivate")
    @PreAuthorize("hasRole('ADMIN')")
    public String deactivate(@PathVariable Long id, @AuthenticationPrincipal AppUserDetails me, RedirectAttributes ra) {
        service.deactivate(id, me);
        ra.addFlashAttribute("success", "Employee deactivated. Their history is kept and their login is disabled.");
        return "redirect:/employees/" + id;
    }

    @PostMapping("/{id}/activate")
    @PreAuthorize("hasRole('ADMIN')")
    public String activate(@PathVariable Long id, @AuthenticationPrincipal AppUserDetails me, RedirectAttributes ra) {
        service.activate(id, me);
        ra.addFlashAttribute("success", "Employee reactivated.");
        return "redirect:/employees/" + id;
    }

    private void prepareForm(Model model, Long excludeId) {
        model.addAttribute("departments", departments.findByActiveTrueOrderByNameAsc());
        model.addAttribute("managers", employees.findByStatusOrderByFullNameAsc(EmploymentStatus.ACTIVE).stream()
                .filter(m -> excludeId == null || !m.getId().equals(excludeId)).toList());
    }
}
