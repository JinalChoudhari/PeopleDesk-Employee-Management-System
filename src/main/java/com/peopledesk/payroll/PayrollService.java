package com.peopledesk.payroll;

import com.peopledesk.audit.AuditService;
import com.peopledesk.auth.AppUserDetails;
import com.peopledesk.common.BusinessException;
import com.peopledesk.employee.Employee;
import com.peopledesk.employee.EmployeeRepository;
import com.peopledesk.employee.EmploymentStatus;
import com.peopledesk.notification.Notifier;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.List;

/** Basic payroll: Net Pay = Gross Salary - Total Deductions. No statutory calculations (PF, ESI, TDS) in this version. */
@Service
@RequiredArgsConstructor
public class PayrollService {

    public enum Scope { SINGLE, DEPARTMENT, ALL }

    /** Summary of a generation run. */
    public record GenerateResult(int created, List<String> withoutSalary, int alreadyExisting) {}

    private static final BigDecimal MAX_AMOUNT = new BigDecimal("99999999.99");

    private final SalaryConfigRepository salaries;
    private final PayrollRepository payroll;
    private final EmployeeRepository employees;
    private final Notifier notifier;
    private final AuditService audit;

    // ------------------------------------------------------------ salary configuration

    @Transactional(readOnly = true)
    public List<SalaryRow> salaryRows() {
        return employees.findByStatusOrderByFullNameAsc(EmploymentStatus.ACTIVE).stream()
                .map(e -> new SalaryRow(e, salaries.findByEmployeeId(e.getId()).map(SalaryConfig::getGrossSalary).orElse(null)))
                .toList();
    }

    @Transactional
    public void setSalary(Long employeeId, BigDecimal gross) {
        BigDecimal amount = money(gross);
        if (amount.signum() <= 0) throw new BusinessException("Salary must be greater than zero.");
        Employee e = employees.findById(employeeId).orElseThrow(() -> new BusinessException("Employee not found."));
        SalaryConfig cfg = salaries.findByEmployeeId(employeeId).orElseGet(() -> {
            SalaryConfig n = new SalaryConfig();
            n.setEmployee(e);
            return n;
        });
        cfg.setGrossSalary(amount);
        cfg.setUpdatedAt(LocalDateTime.now());
        salaries.save(cfg);
        audit.log("SALARY_UPDATED", "Employee", employeeId, e.getEmployeeCode() + " salary configuration changed");
    }

    // ------------------------------------------------------------ generation

    /** All-or-nothing: if anything throws, no payroll record from this run is saved. */
    @Transactional
    public GenerateResult generate(YearMonth month, Scope scope, Long employeeId, Long departmentId,
                                   BigDecimal deductions, String notes, AppUserDetails actor) {
        if (month == null) throw new BusinessException("Choose a payroll month.");
        if (month.isAfter(YearMonth.now())) throw new BusinessException("You cannot generate payroll for a future month.");
        if (scope == null) throw new BusinessException("Choose who to generate payroll for.");

        BigDecimal ded = deductions == null ? BigDecimal.ZERO.setScale(2) : money(deductions);
        if (ded.signum() < 0) throw new BusinessException("Deductions cannot be negative.");
        if (scope != Scope.SINGLE && ded.signum() != 0) {
            throw new BusinessException("Deductions can only be entered when generating for one employee. Generate first, then edit each record.");
        }
        String cleanNotes = clean(notes);

        List<Employee> targets = switch (scope) {
            case SINGLE -> {
                if (employeeId == null) throw new BusinessException("Choose an employee.");
                yield List.of(employees.findById(employeeId).orElseThrow(() -> new BusinessException("Employee not found.")));
            }
            case DEPARTMENT -> {
                if (departmentId == null) throw new BusinessException("Choose a department.");
                yield employees.search(null, departmentId, null, EmploymentStatus.ACTIVE, PageRequest.of(0, 10000)).getContent();
            }
            case ALL -> employees.findByStatusOrderByFullNameAsc(EmploymentStatus.ACTIVE);
        };

        int created = 0;
        int existing = 0;
        List<String> withoutSalary = new ArrayList<>();
        for (Employee e : targets) {
            SalaryConfig cfg = salaries.findByEmployeeId(e.getId()).orElse(null);
            if (cfg == null) {
                if (scope == Scope.SINGLE) throw new BusinessException("No salary is configured for " + e.getFullName() + ". Set it under Salaries first.");
                withoutSalary.add(e.getFullName());
                continue;
            }
            if (payroll.findByEmployeeIdAndPayMonth(e.getId(), month.atDay(1)).isPresent()) {
                if (scope == Scope.SINGLE) throw new BusinessException("Payroll for " + e.getFullName() + " is already generated for that month. Edit its deductions instead.");
                existing++;
                continue;
            }
            if (ded.compareTo(cfg.getGrossSalary()) > 0) throw new BusinessException("Deductions cannot exceed the gross salary.");

            Payroll p = new Payroll();
            p.setEmployee(e);
            p.setPayMonth(month.atDay(1));
            p.setGrossSalary(cfg.getGrossSalary());
            p.setDeductions(ded);
            p.setNetPay(netPay(cfg.getGrossSalary(), ded));
            p.setDeductionNotes(cleanNotes);
            p.setGeneratedBy(actor.getUsername());
            payroll.save(p);
            notifier.payslipReady(p);
            created++;
        }
        audit.log("PAYROLL_GENERATED", "Payroll", null,
                month + ": " + created + " created, " + existing + " already existed, " + withoutSalary.size() + " without salary");
        return new GenerateResult(created, withoutSalary, existing);
    }

    @Transactional
    public Payroll updateDeductions(Long id, BigDecimal deductions, String notes) {
        Payroll p = get(id);
        BigDecimal ded = money(deductions == null ? BigDecimal.ZERO : deductions);
        if (ded.signum() < 0) throw new BusinessException("Deductions cannot be negative.");
        if (ded.compareTo(p.getGrossSalary()) > 0) throw new BusinessException("Deductions cannot exceed the gross salary.");
        p.setDeductions(ded);
        p.setNetPay(netPay(p.getGrossSalary(), ded));
        p.setDeductionNotes(clean(notes));
        audit.log("PAYROLL_UPDATED", "Payroll", id, p.getEmployee().getEmployeeCode() + " " + p.getMonthLabel() + " deductions changed");
        return p;
    }

    // ------------------------------------------------------------ reading

    @Transactional(readOnly = true)
    public Page<Payroll> search(YearMonth month, Long employeeId, int page) {
        return payroll.search(month == null ? null : month.atDay(1), employeeId, PageRequest.of(Math.max(page, 0), 15));
    }

    @Transactional(readOnly = true)
    public Page<Payroll> forEmployee(Long employeeId, int page) {
        return payroll.findByEmployeeIdOrderByPayMonthDesc(employeeId, PageRequest.of(Math.max(page, 0), 12));
    }

    /** A payslip may be opened by its owner or by an Admin; nobody else. */
    @Transactional(readOnly = true)
    public Payroll viewPayslip(Long id, AppUserDetails me) {
        Payroll p = get(id);
        boolean owner = me.getEmployeeId() != null && me.getEmployeeId().equals(p.getEmployee().getId());
        if (!owner && !me.isAdmin()) throw new AccessDeniedException("You can only view your own payslips.");
        return p;
    }

    // ------------------------------------------------------------ helpers

    /** Net Pay = Gross Salary - Total Deductions */
    public static BigDecimal netPay(BigDecimal gross, BigDecimal deductions) {
        return gross.subtract(deductions).setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal money(BigDecimal v) {
        if (v == null) throw new BusinessException("Enter an amount.");
        BigDecimal r = v.setScale(2, RoundingMode.HALF_UP);
        if (r.abs().compareTo(MAX_AMOUNT) > 0) throw new BusinessException("That amount is too large.");
        return r;
    }

    private String clean(String s) {
        if (s == null || s.isBlank()) return null;
        String t = s.trim();
        if (t.length() > 300) throw new BusinessException("Keep the notes under 300 characters.");
        return t;
    }

    private Payroll get(Long id) {
        return payroll.findById(id).orElseThrow(() -> new BusinessException("Payroll record not found."));
    }
}
