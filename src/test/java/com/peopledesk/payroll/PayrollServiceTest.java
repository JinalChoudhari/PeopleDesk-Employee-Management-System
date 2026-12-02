package com.peopledesk.payroll;

import com.peopledesk.audit.AuditService;
import com.peopledesk.auth.AppUserDetails;
import com.peopledesk.common.BusinessException;
import com.peopledesk.department.Department;
import com.peopledesk.employee.Employee;
import com.peopledesk.employee.EmployeeRepository;
import com.peopledesk.notification.Notifier;
import com.peopledesk.user.AppUser;
import com.peopledesk.user.Role;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.YearMonth;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PayrollServiceTest {

    @Mock SalaryConfigRepository salaries;
    @Mock PayrollRepository payroll;
    @Mock EmployeeRepository employees;
    @Mock Notifier notifier;
    @Mock AuditService audit;

    PayrollService service;
    AppUserDetails admin;
    Employee employee;

    @BeforeEach
    void setUp() {
        service = new PayrollService(salaries, payroll, employees, notifier, audit);
        AppUser u = new AppUser();
        u.setId(1L);
        u.setUsername("admin");
        u.setPasswordHash("x");
        u.setRole(Role.ADMIN);
        admin = new AppUserDetails(u);

        Department d = new Department();
        d.setId(1L);
        d.setName("IT");
        employee = new Employee();
        employee.setId(5L);
        employee.setEmployeeCode("EMP0005");
        employee.setFullName("Asha Rao");
        employee.setDepartment(d);
    }

    @Test
    void netPayIsGrossMinusDeductions() {
        assertEquals(new BigDecimal("42500.00"), PayrollService.netPay(new BigDecimal("50000.00"), new BigDecimal("7500.00")));
    }

    @Test
    void generatesPayrollForOneEmployee() {
        SalaryConfig cfg = new SalaryConfig();
        cfg.setGrossSalary(new BigDecimal("50000.00"));
        when(employees.findById(5L)).thenReturn(Optional.of(employee));
        when(salaries.findByEmployeeId(5L)).thenReturn(Optional.of(cfg));
        when(payroll.findByEmployeeIdAndPayMonth(any(), any())).thenReturn(Optional.empty());

        PayrollService.GenerateResult r = service.generate(YearMonth.now().minusMonths(1), PayrollService.Scope.SINGLE,
                5L, null, new BigDecimal("2500"), "Advance", admin);

        assertEquals(1, r.created());
        ArgumentCaptor<Payroll> saved = ArgumentCaptor.forClass(Payroll.class);
        verify(payroll).save(saved.capture());
        assertEquals(new BigDecimal("47500.00"), saved.getValue().getNetPay());
        assertEquals(new BigDecimal("2500.00"), saved.getValue().getDeductions());
    }

    @Test
    void rejectsDeductionsAboveGross() {
        SalaryConfig cfg = new SalaryConfig();
        cfg.setGrossSalary(new BigDecimal("1000.00"));
        when(employees.findById(5L)).thenReturn(Optional.of(employee));
        when(salaries.findByEmployeeId(5L)).thenReturn(Optional.of(cfg));
        when(payroll.findByEmployeeIdAndPayMonth(any(), any())).thenReturn(Optional.empty());

        assertThrows(BusinessException.class, () -> service.generate(YearMonth.now(), PayrollService.Scope.SINGLE,
                5L, null, new BigDecimal("1500"), null, admin));
        verify(payroll, never()).save(any());
    }

    @Test
    void rejectsFutureMonthAndDuplicateMonth() {
        assertThrows(BusinessException.class, () -> service.generate(YearMonth.now().plusMonths(1), PayrollService.Scope.ALL,
                null, null, null, null, admin));

        SalaryConfig cfg = new SalaryConfig();
        cfg.setGrossSalary(new BigDecimal("1000.00"));
        when(employees.findById(5L)).thenReturn(Optional.of(employee));
        when(salaries.findByEmployeeId(5L)).thenReturn(Optional.of(cfg));
        when(payroll.findByEmployeeIdAndPayMonth(any(), any())).thenReturn(Optional.of(new Payroll()));
        assertThrows(BusinessException.class, () -> service.generate(YearMonth.now(), PayrollService.Scope.SINGLE,
                5L, null, null, null, admin));
    }

    @Test
    void groupGenerationRejectsDeductions() {
        assertThrows(BusinessException.class, () -> service.generate(YearMonth.now(), PayrollService.Scope.ALL,
                null, null, new BigDecimal("100"), null, admin));
    }

    @Test
    void salaryMustBePositive() {
        assertThrows(BusinessException.class, () -> service.setSalary(5L, BigDecimal.ZERO));
    }
}
