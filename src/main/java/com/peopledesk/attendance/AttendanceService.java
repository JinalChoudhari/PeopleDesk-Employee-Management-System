package com.peopledesk.attendance;

import com.peopledesk.audit.AuditService;
import com.peopledesk.auth.AppUserDetails;
import com.peopledesk.common.BusinessException;
import com.peopledesk.employee.Employee;
import com.peopledesk.employee.EmployeeRepository;
import com.peopledesk.employee.EmployeeService;
import com.peopledesk.settings.SettingsService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AttendanceService {

    private final AttendanceRepository repository;
    private final EmployeeRepository employees;
    private final EmployeeService employeeService;
    private final SettingsService settings;
    private final AuditService audit;

    // ----------------------------------------------------- employee actions

    /** The time always comes from the server clock, never from the browser. */
    @Transactional
    public Attendance checkIn(AppUserDetails me) {
        Employee emp = requireEmployee(me);
        LocalDateTime now = LocalDateTime.now();
        Attendance a = repository.findByEmployeeIdAndWorkDate(emp.getId(), now.toLocalDate()).orElseGet(() -> {
            Attendance n = new Attendance();
            n.setEmployee(emp);
            n.setWorkDate(now.toLocalDate());
            return n;
        });
        if (a.getCheckIn() != null) throw new BusinessException("You have already checked in today.");
        a.setCheckIn(now);
        a.setStatus(AttendanceStatus.PRESENT);
        a.setLate(isLate(now.toLocalTime()));
        return repository.save(a);
    }

    @Transactional
    public Attendance checkOut(AppUserDetails me) {
        Employee emp = requireEmployee(me);
        LocalDateTime now = LocalDateTime.now();
        Attendance a = repository.findByEmployeeIdAndWorkDate(emp.getId(), now.toLocalDate())
                .filter(r -> r.getCheckIn() != null)
                .orElseThrow(() -> new BusinessException("Check in first before checking out."));
        if (a.getCheckOut() != null) throw new BusinessException("You have already checked out today.");
        a.setCheckOut(now);
        applyOutcome(a);
        return repository.save(a);
    }

    // ----------------------------------------------------- Admin / HR correction

    @Transactional
    public Attendance correct(AttendanceCorrectionForm f, AppUserDetails actor) {
        if (f.getWorkDate().isAfter(LocalDate.now())) throw new BusinessException("You cannot record attendance for a future date.");
        Employee emp = employees.findById(f.getEmployeeId()).orElseThrow(() -> new BusinessException("Employee not found."));
        employeeService.checkCanEdit(emp, actor);

        LocalDateTime in = f.getCheckInTime() == null ? null : f.getWorkDate().atTime(f.getCheckInTime());
        LocalDateTime out = f.getCheckOutTime() == null ? null : f.getWorkDate().atTime(f.getCheckOutTime());
        if (out != null && in == null) throw new BusinessException("Enter a check-in time when you enter a check-out time.");
        if (in != null && out != null && !out.isAfter(in)) throw new BusinessException("Check-out must be after check-in.");

        Attendance a = repository.findByEmployeeIdAndWorkDate(emp.getId(), f.getWorkDate()).orElse(null);
        String before = a == null ? "no record" : describe(a);
        if (a == null) {
            a = new Attendance();
            a.setEmployee(emp);
            a.setWorkDate(f.getWorkDate());
        }
        a.setStatus(f.getStatus());
        a.setCheckIn(in);
        a.setCheckOut(out);
        a.setLate(in != null && isLate(in.toLocalTime()));
        a.setEarlyLeave(out != null && settings.isScheduleConfigured() && out.toLocalTime().isBefore(settings.workEnd()));
        a.setCorrectionReason(f.getReason().trim());
        a.setCorrectedBy(actor.getUsername());
        a.setCorrectedAt(LocalDateTime.now());
        repository.save(a);

        audit.log("ATTENDANCE_CORRECTED", "Attendance", a.getId(),
                emp.getEmployeeCode() + " " + f.getWorkDate() + ": " + before + " -> " + describe(a) + ". Reason: " + a.getCorrectionReason());
        return a;
    }

    // ----------------------------------------------------- reading

    @Transactional(readOnly = true)
    public Optional<Attendance> today(Long employeeId) {
        return repository.findByEmployeeIdAndWorkDate(employeeId, LocalDate.now());
    }

    @Transactional(readOnly = true)
    public Optional<Attendance> find(Long employeeId, LocalDate date) {
        return repository.findByEmployeeIdAndWorkDate(employeeId, date);
    }

    @Transactional(readOnly = true)
    public Page<Attendance> search(LocalDate from, LocalDate to, Long empId, Long deptId, AttendanceStatus status, int page) {
        return repository.search(from, to, empId, deptId, status, PageRequest.of(Math.max(page, 0), 15));
    }

    @Transactional(readOnly = true)
    public List<DayRow> monthView(Long employeeId, YearMonth month) {
        LocalDate from = month.atDay(1);
        LocalDate to = month.atEndOfMonth();
        LocalDate today = LocalDate.now();
        Map<LocalDate, Attendance> records = repository.findByEmployeeIdAndWorkDateBetweenOrderByWorkDateDesc(employeeId, from, to)
                .stream().collect(Collectors.toMap(Attendance::getWorkDate, Function.identity()));
        Map<LocalDate, String> holidays = settings.holidayNames(from, to);

        List<DayRow> rows = new ArrayList<>();
        for (LocalDate d = to; !d.isBefore(from); d = d.minusDays(1)) {
            if (d.isAfter(today)) continue;
            Attendance a = records.get(d);
            String note = null;
            if (a == null) {
                if (holidays.containsKey(d)) note = "Holiday: " + holidays.get(d);
                else if (!settings.isWorkingWeekday(d)) note = "Weekly off";
                else note = "No record";
            }
            rows.add(new DayRow(d, a, note));
        }
        return rows;
    }

    /** Totals are counted only from records that really exist. */
    @Transactional(readOnly = true)
    public Map<String, Long> monthSummary(Long employeeId, YearMonth month) {
        List<Attendance> list = repository.findByEmployeeIdAndWorkDateBetweenOrderByWorkDateDesc(employeeId, month.atDay(1), month.atEndOfMonth());
        Map<String, Long> summary = new LinkedHashMap<>();
        summary.put("Present days", list.stream().filter(a -> a.getStatus() == AttendanceStatus.PRESENT).count());
        summary.put("Half days", list.stream().filter(a -> a.getStatus() == AttendanceStatus.HALF_DAY).count());
        summary.put("Leave days", list.stream().filter(a -> a.getStatus() == AttendanceStatus.LEAVE).count());
        if (settings.isScheduleConfigured()) {
            summary.put("Late arrivals", list.stream().filter(Attendance::isLate).count());
            summary.put("Early departures", list.stream().filter(Attendance::isEarlyLeave).count());
        }
        return summary;
    }

    // ----------------------------------------------------- helpers

    private boolean isLate(LocalTime time) {
        return settings.isScheduleConfigured() && time.isAfter(settings.workStart().plusMinutes(settings.graceMinutes()));
    }

    /** After check-out: early-leave flag and (when a schedule exists) Half Day if under half the scheduled hours. */
    private void applyOutcome(Attendance a) {
        if (!settings.isScheduleConfigured()) return;
        a.setEarlyLeave(a.getCheckOut().toLocalTime().isBefore(settings.workEnd()));
        long scheduled = Duration.between(settings.workStart(), settings.workEnd()).toMinutes();
        long worked = Duration.between(a.getCheckIn(), a.getCheckOut()).toMinutes();
        a.setStatus(worked * 2 < scheduled ? AttendanceStatus.HALF_DAY : AttendanceStatus.PRESENT);
    }

    private String describe(Attendance a) {
        String in = a.getCheckIn() == null ? "-" : a.getCheckIn().toLocalTime().withSecond(0).withNano(0).toString();
        String out = a.getCheckOut() == null ? "-" : a.getCheckOut().toLocalTime().withSecond(0).withNano(0).toString();
        return a.getStatus() + " (" + in + " to " + out + ")";
    }

    private Employee requireEmployee(AppUserDetails me) {
        if (me.getEmployeeId() == null) throw new BusinessException("Your account is not linked to an employee profile.");
        return employees.findById(me.getEmployeeId()).filter(Employee::isActive)
                .orElseThrow(() -> new BusinessException("Your employee profile is not active."));
    }
}
