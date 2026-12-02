package com.peopledesk.attendance;

import com.peopledesk.auth.AppUserDetails;
import com.peopledesk.common.BusinessException;
import com.peopledesk.common.PageUrl;
import com.peopledesk.department.DepartmentRepository;
import com.peopledesk.employee.EmployeeRepository;
import com.peopledesk.employee.EmploymentStatus;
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
import java.time.YearMonth;
import java.time.format.DateTimeParseException;

@Controller
@RequestMapping("/attendance")
@RequiredArgsConstructor
public class AttendanceController {

    private final AttendanceService service;
    private final EmployeeRepository employees;
    private final DepartmentRepository departments;

    // ------------------------------------------------------ my attendance

    @GetMapping("/me")
    public String mine(@RequestParam(required = false) String month, @AuthenticationPrincipal AppUserDetails me, Model model) {
        YearMonth ym = parseMonth(month);
        model.addAttribute("hasProfile", me.getEmployeeId() != null);
        if (me.getEmployeeId() != null) {
            model.addAttribute("today", service.today(me.getEmployeeId()).orElse(null));
            model.addAttribute("rows", service.monthView(me.getEmployeeId(), ym));
            model.addAttribute("summary", service.monthSummary(me.getEmployeeId(), ym));
        }
        model.addAttribute("month", ym.toString());
        model.addAttribute("prevMonth", ym.minusMonths(1).toString());
        model.addAttribute("nextMonth", ym.isBefore(YearMonth.now()) ? ym.plusMonths(1).toString() : null);
        return "attendance/my";
    }

    @PostMapping("/check-in")
    public String checkIn(@AuthenticationPrincipal AppUserDetails me, @RequestParam(defaultValue = "me") String from, RedirectAttributes ra) {
        service.checkIn(me);
        ra.addFlashAttribute("success", "Checked in. Have a good day!");
        return back(from);
    }

    @PostMapping("/check-out")
    public String checkOut(@AuthenticationPrincipal AppUserDetails me, @RequestParam(defaultValue = "me") String from, RedirectAttributes ra) {
        service.checkOut(me);
        ra.addFlashAttribute("success", "Checked out. See you tomorrow!");
        return back(from);
    }

    // ------------------------------------------------------ Admin / HR overview

    @GetMapping
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public String overview(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                           @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                           @RequestParam(required = false) Long employeeId,
                           @RequestParam(required = false) Long departmentId,
                           @RequestParam(required = false) AttendanceStatus status,
                           @RequestParam(defaultValue = "0") int page, Model model) {
        LocalDate f = from != null ? from : LocalDate.now();
        LocalDate t = to != null ? to : f;
        if (t.isBefore(f)) throw new BusinessException("The end date cannot be before the start date.");
        model.addAttribute("page", service.search(f, t, employeeId, departmentId, status, page));
        model.addAttribute("from", f);
        model.addAttribute("to", t);
        model.addAttribute("employeeId", employeeId);
        model.addAttribute("departmentId", departmentId);
        model.addAttribute("status", status);
        model.addAttribute("statuses", AttendanceStatus.values());
        model.addAttribute("departments", departments.findAllByOrderByNameAsc());
        model.addAttribute("employees", employees.findAll(org.springframework.data.domain.Sort.by("fullName")));
        model.addAttribute("pagerUrl", PageUrl.build("/attendance", "from", f, "to", t, "employeeId", employeeId,
                "departmentId", departmentId, "status", status));
        return "attendance/overview";
    }

    @GetMapping("/correct")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public String correctForm(@RequestParam(required = false) Long employeeId,
                              @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                              Model model) {
        AttendanceCorrectionForm form = new AttendanceCorrectionForm();
        form.setEmployeeId(employeeId);
        form.setWorkDate(date != null ? date : LocalDate.now());
        form.setStatus(AttendanceStatus.PRESENT);
        if (employeeId != null) {
            service.find(employeeId, form.getWorkDate()).ifPresent(a -> {
                form.setStatus(a.getStatus());
                form.setCheckInTime(a.getCheckIn() == null ? null : a.getCheckIn().toLocalTime().withSecond(0).withNano(0));
                form.setCheckOutTime(a.getCheckOut() == null ? null : a.getCheckOut().toLocalTime().withSecond(0).withNano(0));
            });
        }
        model.addAttribute("form", form);
        prepareCorrection(model);
        return "attendance/correct";
    }

    @PostMapping("/correct")
    @PreAuthorize("hasAnyRole('ADMIN','HR')")
    public String correct(@Valid @ModelAttribute("form") AttendanceCorrectionForm form, BindingResult result,
                          @AuthenticationPrincipal AppUserDetails me, Model model, RedirectAttributes ra) {
        if (!result.hasErrors()) {
            try {
                service.correct(form, me);
                ra.addFlashAttribute("success", "Attendance saved and recorded in the activity log.");
                return "redirect:/attendance?from=" + form.getWorkDate() + "&to=" + form.getWorkDate();
            } catch (BusinessException ex) {
                model.addAttribute("error", ex.getMessage());
            }
        }
        prepareCorrection(model);
        return "attendance/correct";
    }

    private void prepareCorrection(Model model) {
        model.addAttribute("employees", employees.findByStatusOrderByFullNameAsc(EmploymentStatus.ACTIVE));
        model.addAttribute("statuses", AttendanceStatus.values());
    }

    private String back(String from) {
        return "dashboard".equals(from) ? "redirect:/dashboard" : "redirect:/attendance/me";
    }

    private YearMonth parseMonth(String month) {
        try {
            YearMonth ym = month == null || month.isBlank() ? YearMonth.now() : YearMonth.parse(month);
            return ym.isAfter(YearMonth.now()) ? YearMonth.now() : ym;
        } catch (DateTimeParseException e) {
            return YearMonth.now();
        }
    }
}
