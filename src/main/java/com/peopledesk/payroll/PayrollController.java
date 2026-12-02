package com.peopledesk.payroll;

import com.peopledesk.auth.AppUserDetails;
import com.peopledesk.common.BusinessException;
import com.peopledesk.common.PageUrl;
import com.peopledesk.department.DepartmentRepository;
import com.peopledesk.employee.EmployeeRepository;
import com.peopledesk.employee.EmploymentStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;

/** Payroll administration is Admin-only in this version. */
@Controller
@RequestMapping("/payroll")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class PayrollController {

    private final PayrollService service;
    private final EmployeeRepository employees;
    private final DepartmentRepository departments;

    @GetMapping
    public String history(@RequestParam(required = false) String month, @RequestParam(required = false) Long employeeId,
                          @RequestParam(defaultValue = "0") int page, Model model) {
        YearMonth ym = parseMonth(month, false);
        model.addAttribute("page", service.search(ym, employeeId, page));
        model.addAttribute("month", ym == null ? "" : ym.toString());
        model.addAttribute("employeeId", employeeId);
        model.addAttribute("employees", employees.findAll(org.springframework.data.domain.Sort.by("fullName")));
        model.addAttribute("pagerUrl", PageUrl.build("/payroll", "month", ym == null ? null : ym.toString(), "employeeId", employeeId));
        return "payroll/list";
    }

    @GetMapping("/salaries")
    public String salaries(Model model) {
        model.addAttribute("rows", service.salaryRows());
        return "payroll/salaries";
    }

    @PostMapping("/salaries")
    public String saveSalary(@RequestParam Long employeeId, @RequestParam BigDecimal grossSalary, RedirectAttributes ra) {
        service.setSalary(employeeId, grossSalary);
        ra.addFlashAttribute("success", "Salary saved.");
        return "redirect:/payroll/salaries";
    }

    @GetMapping("/generate")
    public String generateForm(Model model) {
        model.addAttribute("currentMonth", YearMonth.now().toString());
        model.addAttribute("employees", employees.findByStatusOrderByFullNameAsc(EmploymentStatus.ACTIVE));
        model.addAttribute("departments", departments.findByActiveTrueOrderByNameAsc());
        return "payroll/generate";
    }

    @PostMapping("/generate")
    public String generate(@RequestParam String month, @RequestParam PayrollService.Scope scope,
                           @RequestParam(required = false) Long employeeId,
                           @RequestParam(required = false) Long departmentId,
                           @RequestParam(required = false) BigDecimal deductions,
                           @RequestParam(required = false) String notes,
                           @AuthenticationPrincipal AppUserDetails me, RedirectAttributes ra) {
        YearMonth ym = parseMonth(month, true);
        PayrollService.GenerateResult r = service.generate(ym, scope, employeeId, departmentId, deductions, notes, me);
        StringBuilder msg = new StringBuilder(r.created() + " payslip(s) generated for " + ym + ".");
        if (r.alreadyExisting() > 0) msg.append(" ").append(r.alreadyExisting()).append(" already existed and were left unchanged.");
        if (!r.withoutSalary().isEmpty()) msg.append(" Skipped (no salary set): ").append(String.join(", ", r.withoutSalary())).append(".");
        ra.addFlashAttribute("success", msg.toString());
        return "redirect:/payroll?month=" + ym;
    }

    @PostMapping("/{id}/deductions")
    public String deductions(@PathVariable Long id, @RequestParam BigDecimal deductions,
                             @RequestParam(required = false) String notes, RedirectAttributes ra) {
        service.updateDeductions(id, deductions, notes);
        ra.addFlashAttribute("success", "Deductions updated and net pay recalculated.");
        return "redirect:/payroll";
    }

    private YearMonth parseMonth(String month, boolean required) {
        if (month == null || month.isBlank()) {
            if (required) throw new BusinessException("Choose a payroll month.");
            return null;
        }
        try {
            return YearMonth.parse(month);
        } catch (DateTimeParseException e) {
            throw new BusinessException("Enter the month as yyyy-MM.");
        }
    }
}
