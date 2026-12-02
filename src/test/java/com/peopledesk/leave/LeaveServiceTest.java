package com.peopledesk.leave;

import com.peopledesk.attendance.AttendanceRepository;
import com.peopledesk.audit.AuditService;
import com.peopledesk.auth.AppUserDetails;
import com.peopledesk.common.BusinessException;
import com.peopledesk.department.Department;
import com.peopledesk.employee.Employee;
import com.peopledesk.employee.EmployeeRepository;
import com.peopledesk.notification.Notifier;
import com.peopledesk.settings.SettingsService;
import com.peopledesk.user.AppUser;
import com.peopledesk.user.Role;
import com.peopledesk.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LeaveServiceTest {

    @Mock LeaveRequestRepository requests;
    @Mock EmployeeRepository employees;
    @Mock AttendanceRepository attendance;
    @Mock UserRepository users;
    @Mock SettingsService settings;
    @Mock Notifier notifier;
    @Mock AuditService audit;

    LeaveService service;
    AppUserDetails employeeUser;
    Employee employee;
    LocalDate start = LocalDate.of(2026, 12, 7);
    LocalDate end = LocalDate.of(2026, 12, 8);

    @BeforeEach
    void setUp() {
        service = new LeaveService(requests, employees, attendance, users, settings, notifier, audit);
        Department d = new Department();
        d.setId(1L);
        d.setName("IT");
        employee = new Employee();
        employee.setId(5L);
        employee.setEmployeeCode("EMP0005");
        employee.setFullName("Asha Rao");
        employee.setDepartment(d);

        AppUser u = new AppUser();
        u.setId(2L);
        u.setUsername("emp1");
        u.setPasswordHash("x");
        u.setRole(Role.EMPLOYEE);
        u.setEmployee(employee);
        employeeUser = new AppUserDetails(u);
        when(employees.findById(5L)).thenReturn(Optional.of(employee));
    }

    private LeaveForm form(LeaveType type) {
        LeaveForm f = new LeaveForm();
        f.setLeaveType(type);
        f.setStartDate(start);
        f.setEndDate(end);
        f.setReason("Family event");
        return f;
    }

    @Test
    void endBeforeStartIsRejected() {
        LeaveForm f = form(LeaveType.CASUAL);
        f.setEndDate(start.minusDays(1));
        assertThrows(BusinessException.class, () -> service.apply(employeeUser, f));
    }

    @Test
    void overlappingRequestIsRejected() {
        when(settings.workingDaysBetween(start, end)).thenReturn(List.of(start, end));
        when(requests.existsOverlap(5L, start, end)).thenReturn(true);
        assertThrows(BusinessException.class, () -> service.apply(employeeUser, form(LeaveType.CASUAL)));
        verify(requests, never()).save(any());
    }

    @Test
    void insufficientBalanceIsRejected() {
        when(settings.workingDaysBetween(start, end)).thenReturn(List.of(start, end));
        when(requests.existsOverlap(5L, start, end)).thenReturn(false);
        when(settings.annualDays(LeaveType.CASUAL)).thenReturn(1);
        when(requests.sumDays(any(), any(), any(), any(), any())).thenReturn(0L);
        assertThrows(BusinessException.class, () -> service.apply(employeeUser, form(LeaveType.CASUAL)));
    }

    @Test
    void validRequestIsSavedAsPendingWithWorkingDayCount() {
        when(settings.workingDaysBetween(start, end)).thenReturn(List.of(start, end));
        when(requests.existsOverlap(5L, start, end)).thenReturn(false);
        when(settings.annualDays(LeaveType.CASUAL)).thenReturn(12);
        when(requests.sumDays(any(), any(), any(), any(), any())).thenReturn(0L);

        LeaveRequest r = service.apply(employeeUser, form(LeaveType.CASUAL));

        assertEquals(LeaveStatus.PENDING, r.getStatus());
        assertEquals(2, r.getDays());
        verify(notifier).leaveSubmitted(r);
    }
}
