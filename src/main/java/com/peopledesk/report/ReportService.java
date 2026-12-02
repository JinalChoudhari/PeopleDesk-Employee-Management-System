package com.peopledesk.report;

import com.peopledesk.attendance.Attendance;
import com.peopledesk.attendance.AttendanceRepository;
import com.peopledesk.attendance.AttendanceStatus;
import com.peopledesk.common.BusinessException;
import com.peopledesk.department.Department;
import com.peopledesk.department.DepartmentRepository;
import com.peopledesk.employee.Employee;
import com.peopledesk.employee.EmployeeRepository;
import com.peopledesk.employee.EmploymentStatus;
import com.peopledesk.leave.LeaveRequest;
import com.peopledesk.leave.LeaveRequestRepository;
import com.peopledesk.leave.LeaveStatus;
import com.peopledesk.leave.LeaveType;
import com.peopledesk.payroll.Payroll;
import com.peopledesk.payroll.PayrollRepository;
import com.peopledesk.task.Task;
import com.peopledesk.task.TaskPriority;
import com.peopledesk.task.TaskRepository;
import com.peopledesk.task.TaskStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Builds report data from the real tables. Role checks happen in ReportController; payroll is Admin-only. */
@Service
@RequiredArgsConstructor
public class ReportService {

    /** Safety cap so a huge export cannot exhaust memory. */
    public static final int MAX_ROWS = 5000;

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd MMM yyyy");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final EmployeeRepository employees;
    private final DepartmentRepository departments;
    private final AttendanceRepository attendance;
    private final LeaveRequestRepository leaves;
    private final TaskRepository tasks;
    private final PayrollRepository payroll;

    @Transactional(readOnly = true)
    public ReportData build(ReportType type, ReportFilter f) {
        return switch (type) {
            case EMPLOYEES -> employeesReport(f);
            case HEADCOUNT -> headcountReport();
            case ATTENDANCE -> attendanceReport(f);
            case LEAVE -> leaveReport(f);
            case TASKS -> tasksReport(f);
            case PAYROLL -> payrollReport(f);
        };
    }

    /** value -> label options for the status filter of each report. */
    public Map<String, String> statusOptions(ReportType type) {
        Map<String, String> m = new LinkedHashMap<>();
        switch (type) {
            case EMPLOYEES -> { for (EmploymentStatus s : EmploymentStatus.values()) m.put(s.name(), s.getLabel()); }
            case ATTENDANCE -> { for (AttendanceStatus s : AttendanceStatus.values()) m.put(s.name(), s.getLabel()); }
            case LEAVE -> { for (LeaveStatus s : LeaveStatus.values()) m.put(s.name(), s.getLabel()); }
            case TASKS -> { for (TaskStatus s : TaskStatus.values()) m.put(s.name(), s.getLabel()); }
            default -> { }
        }
        return m;
    }

    // ------------------------------------------------------------------ reports

    private ReportData employeesReport(ReportFilter f) {
        EmploymentStatus status = parse(EmploymentStatus.class, f.getStatus());
        List<List<String>> rows = new ArrayList<>();
        for (Employee e : employees.search(null, f.getDepartmentId(), null, status, page(Sort.by("fullName"))).getContent()) {
            rows.add(List.of(e.getEmployeeCode(), e.getFullName(), e.getEmail(), s(e.getMobile()), e.getDepartment().getName(),
                    s(e.getDesignation()), e.getJoiningDate() == null ? "" : e.getJoiningDate().format(DATE), e.getStatus().getLabel()));
        }
        return new ReportData("Employee directory",
                List.of("Employee ID", "Name", "Email", "Mobile", "Department", "Designation", "Joined", "Status"), rows);
    }

    private ReportData headcountReport() {
        List<List<String>> rows = new ArrayList<>();
        long totalActive = 0;
        long totalInactive = 0;
        for (Department d : departments.findAllByOrderByNameAsc()) {
            long active = employees.countByDepartmentIdAndStatus(d.getId(), EmploymentStatus.ACTIVE);
            long inactive = employees.countByDepartmentIdAndStatus(d.getId(), EmploymentStatus.INACTIVE);
            totalActive += active;
            totalInactive += inactive;
            rows.add(List.of(d.getName(), d.isActive() ? "Active" : "Inactive", String.valueOf(active), String.valueOf(inactive), String.valueOf(active + inactive)));
        }
        rows.add(List.of("Total", "", String.valueOf(totalActive), String.valueOf(totalInactive), String.valueOf(totalActive + totalInactive)));
        return new ReportData("Department headcount", List.of("Department", "Department status", "Active", "Inactive", "Total"), rows);
    }

    private ReportData attendanceReport(ReportFilter f) {
        LocalDate from = f.getFrom() != null ? f.getFrom() : LocalDate.now().withDayOfMonth(1);
        LocalDate to = f.getTo() != null ? f.getTo() : LocalDate.now();
        if (to.isBefore(from)) throw new BusinessException("The end date cannot be before the start date.");
        AttendanceStatus status = parse(AttendanceStatus.class, f.getStatus());
        List<List<String>> rows = new ArrayList<>();
        for (Attendance a : attendance.search(from, to, f.getEmployeeId(), f.getDepartmentId(), status, page(Sort.unsorted())).getContent()) {
            rows.add(List.of(a.getWorkDate().format(DATE), a.getEmployee().getEmployeeCode(), a.getEmployee().getFullName(),
                    a.getEmployee().getDepartment().getName(), a.getStatus().getLabel(),
                    a.getCheckIn() == null ? "" : a.getCheckIn().format(TIME),
                    a.getCheckOut() == null ? "" : a.getCheckOut().format(TIME),
                    a.getWorkedHours(), a.isLate() ? "Yes" : "", a.isEarlyLeave() ? "Yes" : ""));
        }
        return new ReportData("Attendance " + from.format(DATE) + " to " + to.format(DATE),
                List.of("Date", "Employee ID", "Name", "Department", "Status", "Check in", "Check out", "Worked", "Late", "Early leave"), rows);
    }

    private ReportData leaveReport(ReportFilter f) {
        LeaveStatus status = parse(LeaveStatus.class, f.getStatus());
        LeaveType type = parse(LeaveType.class, f.getLeaveType());
        List<List<String>> rows = new ArrayList<>();
        for (LeaveRequest l : leaves.search(f.getEmployeeId(), status, type, f.getFrom(), f.getTo(), page(Sort.unsorted())).getContent()) {
            if (f.getDepartmentId() != null && !f.getDepartmentId().equals(l.getEmployee().getDepartment().getId())) continue;
            rows.add(List.of(l.getEmployee().getEmployeeCode(), l.getEmployee().getFullName(), l.getEmployee().getDepartment().getName(),
                    l.getLeaveType().getLabel(), l.getStartDate().format(DATE), l.getEndDate().format(DATE), String.valueOf(l.getDays()),
                    l.getStatus().getLabel(), s(l.getDecidedBy()), s(l.getDecisionComment())));
        }
        return new ReportData("Leave requests",
                List.of("Employee ID", "Name", "Department", "Type", "From", "To", "Days", "Status", "Decided by", "Comment"), rows);
    }

    private ReportData tasksReport(ReportFilter f) {
        TaskStatus status = parse(TaskStatus.class, f.getStatus());
        TaskPriority priority = parse(TaskPriority.class, f.getPriority());
        List<List<String>> rows = new ArrayList<>();
        for (Task t : tasks.search(f.getEmployeeId(), f.getDepartmentId(), status, priority, null, null, f.isOverdue(),
                LocalDate.now(), page(Sort.unsorted())).getContent()) {
            rows.add(List.of(t.getTitle(), t.getAssignedTo().getFullName(), t.getAssignedTo().getDepartment().getName(),
                    t.getAssignedBy().getDisplayName(), t.getDueDate().format(DATE), t.getPriority().getLabel(),
                    t.getStatus().getLabel(), t.isOverdue() ? "Yes" : ""));
        }
        return new ReportData("Tasks", List.of("Task", "Assignee", "Department", "Assigned by", "Due", "Priority", "Status", "Overdue"), rows);
    }

    /** With a month: monthly totals. With an employee: that employee's history. */
    private ReportData payrollReport(ReportFilter f) {
        YearMonth ym = null;
        if (f.getMonth() != null && !f.getMonth().isBlank()) {
            try {
                ym = YearMonth.parse(f.getMonth());
            } catch (DateTimeParseException e) {
                throw new BusinessException("Enter the month as yyyy-MM.");
            }
        }
        DecimalFormat money = new DecimalFormat("#,##0.00");
        BigDecimal gross = BigDecimal.ZERO;
        BigDecimal ded = BigDecimal.ZERO;
        BigDecimal net = BigDecimal.ZERO;
        List<List<String>> rows = new ArrayList<>();
        for (Payroll p : payroll.search(ym == null ? null : ym.atDay(1), f.getEmployeeId(), page(Sort.unsorted())).getContent()) {
            gross = gross.add(p.getGrossSalary());
            ded = ded.add(p.getDeductions());
            net = net.add(p.getNetPay());
            rows.add(List.of(p.getMonthLabel(), p.getEmployee().getEmployeeCode(), p.getEmployee().getFullName(),
                    p.getEmployee().getDepartment().getName(), money.format(p.getGrossSalary()),
                    money.format(p.getDeductions()), money.format(p.getNetPay())));
        }
        if (!rows.isEmpty()) rows.add(List.of("Total", "", "", "", money.format(gross), money.format(ded), money.format(net)));
        return new ReportData("Payroll" + (ym != null ? " " + ym : ""),
                List.of("Month", "Employee ID", "Name", "Department", "Gross", "Deductions", "Net pay"), rows);
    }

    // ------------------------------------------------------------------ helpers

    private Pageable page(Sort sort) {
        return PageRequest.of(0, MAX_ROWS, sort);
    }

    private String s(String v) {
        return v == null ? "" : v;
    }

    private <E extends Enum<E>> E parse(Class<E> type, String value) {
        if (value == null || value.isBlank()) return null;
        try {
            return Enum.valueOf(type, value);
        } catch (IllegalArgumentException e) {
            throw new BusinessException("Invalid filter value.");
        }
    }
}
