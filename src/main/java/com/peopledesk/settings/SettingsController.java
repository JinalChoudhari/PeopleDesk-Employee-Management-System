package com.peopledesk.settings;

import com.peopledesk.leave.LeaveType;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.List;

@Controller
@RequestMapping("/settings")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class SettingsController {

    private final SettingsService settings;

    @GetMapping
    public String index(Model model) {
        model.addAttribute("companyName", settings.get("company_name", "PeopleDesk"));
        model.addAttribute("smsLeave", settings.getBool("sms_leave", true));
        model.addAttribute("smsTask", settings.getBool("sms_task", true));
        model.addAttribute("smsAccount", settings.getBool("sms_account", true));
        model.addAttribute("reminderDays", settings.getInt("reminder_days_before", 1));
        model.addAttribute("scheduleConfigured", settings.isScheduleConfigured());
        model.addAttribute("workStart", settings.workStart().toString());
        model.addAttribute("workEnd", settings.workEnd().toString());
        model.addAttribute("grace", settings.graceMinutes());
        model.addAttribute("allDays", settings.allDayCodes());
        model.addAttribute("workingDays", settings.workingDayCodes());
        model.addAttribute("holidays", settings.allHolidays());
        model.addAttribute("policies", settings.allPolicies());
        return "settings/index";
    }

    @PostMapping("/company")
    public String company(@RequestParam String companyName,
                          @RequestParam(defaultValue = "false") boolean smsLeave,
                          @RequestParam(defaultValue = "false") boolean smsTask,
                          @RequestParam(defaultValue = "false") boolean smsAccount,
                          @RequestParam(defaultValue = "1") int reminderDays,
                          RedirectAttributes ra) {
        settings.saveCompany(companyName, smsLeave, smsTask, smsAccount, reminderDays);
        ra.addFlashAttribute("success", "Company settings saved.");
        return "redirect:/settings";
    }

    @PostMapping("/schedule")
    public String schedule(@RequestParam String workStart, @RequestParam String workEnd,
                           @RequestParam int graceMinutes,
                           @RequestParam(required = false) List<String> days, RedirectAttributes ra) {
        settings.saveSchedule(workStart, workEnd, graceMinutes, days);
        ra.addFlashAttribute("success", "Work schedule saved. Late and early flags are now calculated for new attendance.");
        return "redirect:/settings";
    }

    @PostMapping("/holidays")
    public String addHoliday(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                             @RequestParam String name, RedirectAttributes ra) {
        settings.addHoliday(date, name);
        ra.addFlashAttribute("success", "Holiday added.");
        return "redirect:/settings";
    }

    @PostMapping("/holidays/{id}/delete")
    public String deleteHoliday(@PathVariable Long id, RedirectAttributes ra) {
        settings.deleteHoliday(id);
        ra.addFlashAttribute("success", "Holiday removed.");
        return "redirect:/settings";
    }

    @PostMapping("/leave-policy")
    public String policy(@RequestParam LeaveType type, @RequestParam int days, RedirectAttributes ra) {
        settings.updatePolicy(type, days);
        ra.addFlashAttribute("success", type.getLabel() + " entitlement updated.");
        return "redirect:/settings";
    }
}
