package com.peopledesk.settings;

import com.peopledesk.audit.AuditService;
import com.peopledesk.common.BusinessException;
import com.peopledesk.leave.LeaveType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.stream.Collectors;

/** Organisation settings: company name, work schedule, working days, holidays, notification preferences, leave entitlements. */
@Service
@RequiredArgsConstructor
public class SettingsService {

    private static final List<String> DAY_CODES = List.of("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN");

    private final AppSettingRepository settings;
    private final HolidayRepository holidays;
    private final LeavePolicyRepository policies;
    private final AuditService audit;

    // ------------------------------------------------------------- reading

    @Transactional(readOnly = true)
    public String get(String key, String defaultValue) {
        return settings.findById(key).map(AppSetting::getValue).orElse(defaultValue);
    }

    @Transactional(readOnly = true)
    public boolean getBool(String key, boolean defaultValue) {
        return Boolean.parseBoolean(get(key, String.valueOf(defaultValue)));
    }

    @Transactional(readOnly = true)
    public int getInt(String key, int defaultValue) {
        try {
            return Integer.parseInt(get(key, String.valueOf(defaultValue)));
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    /** Late / early / half-day flags are only calculated once an Admin has saved a schedule. */
    public boolean isScheduleConfigured() { return getBool("schedule_configured", false); }

    public LocalTime workStart() { return LocalTime.parse(get("work_start", "09:30")); }

    public LocalTime workEnd() { return LocalTime.parse(get("work_end", "18:00")); }

    public int graceMinutes() { return getInt("grace_minutes", 10); }

    public Set<DayOfWeek> workingWeekdays() {
        Set<DayOfWeek> days = EnumSet.noneOf(DayOfWeek.class);
        for (String code : get("working_days", "MON,TUE,WED,THU,FRI").split(",")) {
            int i = DAY_CODES.indexOf(code.trim());
            if (i >= 0) days.add(DayOfWeek.of(i + 1));
        }
        return days;
    }

    public List<String> workingDayCodes() {
        return workingWeekdays().stream().map(d -> DAY_CODES.get(d.getValue() - 1)).toList();
    }

    public List<String> allDayCodes() { return DAY_CODES; }

    public boolean isWorkingWeekday(LocalDate date) { return workingWeekdays().contains(date.getDayOfWeek()); }

    /** Working days in the range: configured weekdays minus holidays. */
    @Transactional(readOnly = true)
    public List<LocalDate> workingDaysBetween(LocalDate from, LocalDate to) {
        Set<LocalDate> off = holidays.findByHolidayDateBetweenOrderByHolidayDateAsc(from, to).stream()
                .map(Holiday::getHolidayDate).collect(Collectors.toSet());
        Set<DayOfWeek> weekdays = workingWeekdays();
        List<LocalDate> result = new ArrayList<>();
        for (LocalDate d = from; !d.isAfter(to); d = d.plusDays(1)) {
            if (weekdays.contains(d.getDayOfWeek()) && !off.contains(d)) result.add(d);
        }
        return result;
    }

    @Transactional(readOnly = true)
    public Map<LocalDate, String> holidayNames(LocalDate from, LocalDate to) {
        Map<LocalDate, String> map = new HashMap<>();
        holidays.findByHolidayDateBetweenOrderByHolidayDateAsc(from, to).forEach(h -> map.put(h.getHolidayDate(), h.getName()));
        return map;
    }

    @Transactional(readOnly = true)
    public List<Holiday> allHolidays() { return holidays.findAllByOrderByHolidayDateAsc(); }

    @Transactional(readOnly = true)
    public List<LeavePolicy> allPolicies() {
        List<LeavePolicy> list = new ArrayList<>(policies.findAll());
        list.sort(Comparator.comparing(p -> p.getLeaveType().ordinal()));
        return list;
    }

    @Transactional(readOnly = true)
    public int annualDays(LeaveType type) {
        return policies.findByLeaveType(type).map(LeavePolicy::getAnnualDays).orElse(0);
    }

    // ------------------------------------------------------------- writing

    @Transactional
    public void saveCompany(String companyName, boolean smsLeave, boolean smsTask, boolean smsAccount, int reminderDays) {
        String name = companyName == null ? "" : companyName.trim();
        if (name.isEmpty() || name.length() > 100) throw new BusinessException("Enter a company name of up to 100 characters.");
        if (reminderDays < 0 || reminderDays > 14) throw new BusinessException("Deadline reminders can start 0 to 14 days before the due date.");
        put("company_name", name);
        put("sms_leave", String.valueOf(smsLeave));
        put("sms_task", String.valueOf(smsTask));
        put("sms_account", String.valueOf(smsAccount));
        put("reminder_days_before", String.valueOf(reminderDays));
        audit.log("SETTINGS_UPDATED", "Settings", null, "company name and notification preferences");
    }

    @Transactional
    public void saveSchedule(String start, String end, int graceMinutes, List<String> days) {
        LocalTime s;
        LocalTime e;
        try {
            s = LocalTime.parse(start);
            e = LocalTime.parse(end);
        } catch (DateTimeParseException | NullPointerException ex) {
            throw new BusinessException("Enter valid start and end times.");
        }
        if (!e.isAfter(s)) throw new BusinessException("Work end time must be after the start time.");
        if (graceMinutes < 0 || graceMinutes > 120) throw new BusinessException("Grace period must be between 0 and 120 minutes.");
        List<String> valid = days == null ? List.of() : days.stream().filter(DAY_CODES::contains).toList();
        if (valid.isEmpty()) throw new BusinessException("Select at least one working day.");

        put("work_start", s.toString());
        put("work_end", e.toString());
        put("grace_minutes", String.valueOf(graceMinutes));
        put("working_days", String.join(",", DAY_CODES.stream().filter(valid::contains).toList()));
        put("schedule_configured", "true");
        audit.log("SCHEDULE_UPDATED", "Settings", null, "work " + s + "-" + e + ", grace " + graceMinutes + " min, days " + valid);
    }

    @Transactional
    public void addHoliday(LocalDate date, String name) {
        if (date == null) throw new BusinessException("Choose a date.");
        String n = name == null ? "" : name.trim();
        if (n.isEmpty() || n.length() > 100) throw new BusinessException("Enter a holiday name of up to 100 characters.");
        if (holidays.existsByHolidayDate(date)) throw new BusinessException("A holiday is already set on that date.");
        Holiday h = new Holiday();
        h.setHolidayDate(date);
        h.setName(n);
        holidays.save(h);
        audit.log("HOLIDAY_ADDED", "Holiday", h.getId(), date + " " + n);
    }

    @Transactional
    public void deleteHoliday(Long id) {
        Holiday h = holidays.findById(id).orElseThrow(() -> new BusinessException("Holiday not found."));
        holidays.delete(h);
        audit.log("HOLIDAY_REMOVED", "Holiday", id, h.getHolidayDate() + " " + h.getName());
    }

    @Transactional
    public void updatePolicy(LeaveType type, int days) {
        if (days < 0 || days > 365) throw new BusinessException("Enter a number of days between 0 and 365.");
        LeavePolicy p = policies.findByLeaveType(type).orElseGet(() -> {
            LeavePolicy np = new LeavePolicy();
            np.setLeaveType(type);
            return np;
        });
        p.setAnnualDays(days);
        policies.save(p);
        audit.log("LEAVE_POLICY_UPDATED", "LeavePolicy", p.getId(), type + " = " + days + " days per year");
    }

    private void put(String key, String value) {
        settings.save(new AppSetting(key, value));
    }
}
