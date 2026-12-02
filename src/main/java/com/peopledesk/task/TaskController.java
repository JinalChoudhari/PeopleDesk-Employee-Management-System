package com.peopledesk.task;

import com.peopledesk.auth.AppUserDetails;
import com.peopledesk.common.BusinessException;
import com.peopledesk.common.PageUrl;
import com.peopledesk.department.DepartmentRepository;
import com.peopledesk.employee.EmployeeRepository;
import com.peopledesk.employee.EmploymentStatus;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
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
@RequestMapping("/tasks")
@RequiredArgsConstructor
public class TaskController {

    private final TaskService service;
    private final EmployeeRepository employees;
    private final DepartmentRepository departments;

    // ------------------------------------------------------ Admin / HR monitoring

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public String monitor(@RequestParam(required = false) Long employeeId,
                          @RequestParam(required = false) Long departmentId,
                          @RequestParam(required = false) TaskStatus status,
                          @RequestParam(required = false) TaskPriority priority,
                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueFrom,
                          @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dueTo,
                          @RequestParam(defaultValue = "false") boolean overdue,
                          @RequestParam(defaultValue = "0") int page, Model model) {
        model.addAttribute("page", service.search(employeeId, departmentId, status, priority, dueFrom, dueTo, overdue, page));
        model.addAttribute("employeeId", employeeId);
        model.addAttribute("departmentId", departmentId);
        model.addAttribute("status", status);
        model.addAttribute("priority", priority);
        model.addAttribute("dueFrom", dueFrom);
        model.addAttribute("dueTo", dueTo);
        model.addAttribute("overdue", overdue);
        model.addAttribute("statuses", TaskStatus.values());
        model.addAttribute("priorities", TaskPriority.values());
        model.addAttribute("departments", departments.findAllByOrderByNameAsc());
        model.addAttribute("employees", employees.findAll(Sort.by("fullName")));
        model.addAttribute("pagerUrl", PageUrl.build("/tasks", "employeeId", employeeId, "departmentId", departmentId,
                "status", status, "priority", priority, "dueFrom", dueFrom, "dueTo", dueTo, "overdue", overdue ? "true" : null));
        return "tasks/list";
    }

    @GetMapping("/new")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public String newForm(@RequestParam(required = false) Long employeeId, Model model) {
        TaskForm form = new TaskForm();
        form.setAssignedToId(employeeId);
        model.addAttribute("form", form);
        prepareForm(model);
        return "tasks/form";
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public String create(@Valid @ModelAttribute("form") TaskForm form, BindingResult result,
                         @AuthenticationPrincipal AppUserDetails me, Model model, RedirectAttributes ra) {
        if (!result.hasErrors()) {
            try {
                Task t = service.create(form, me);
                ra.addFlashAttribute("success", "Task assigned. The employee has been notified.");
                return "redirect:/tasks/" + t.getId();
            } catch (BusinessException ex) {
                model.addAttribute("error", ex.getMessage());
            }
        }
        prepareForm(model);
        return "tasks/form";
    }

    // ------------------------------------------------------ my tasks

    @GetMapping("/my")
    public String mine(@RequestParam(required = false) TaskStatus status,
                       @RequestParam(defaultValue = "0") int page,
                       @AuthenticationPrincipal AppUserDetails me, Model model) {
        model.addAttribute("hasProfile", me.getEmployeeId() != null);
        if (me.getEmployeeId() != null) {
            model.addAttribute("page", service.search(me.getEmployeeId(), null, status, null, null, null, false, page));
        }
        model.addAttribute("status", status);
        model.addAttribute("statuses", TaskStatus.values());
        model.addAttribute("pagerUrl", PageUrl.build("/tasks/my", "status", status));
        return "tasks/my";
    }

    // ------------------------------------------------------ detail + progress updates

    @GetMapping("/{id}")
    public String detail(@PathVariable Long id, @AuthenticationPrincipal AppUserDetails me, Model model) {
        model.addAttribute("task", service.view(id, me));
        model.addAttribute("history", service.history(id));
        model.addAttribute("statuses", TaskStatus.values());
        return "tasks/detail";
    }

    @PostMapping("/{id}/update")
    public String update(@PathVariable Long id, @RequestParam(required = false) TaskStatus status,
                         @RequestParam(required = false) String comment,
                         @AuthenticationPrincipal AppUserDetails me, RedirectAttributes ra) {
        service.update(id, status, comment, me);
        ra.addFlashAttribute("success", "Task updated.");
        return "redirect:/tasks/" + id;
    }

    private void prepareForm(Model model) {
        model.addAttribute("employees", employees.findByStatusOrderByFullNameAsc(EmploymentStatus.ACTIVE));
        model.addAttribute("priorities", TaskPriority.values());
    }
}
