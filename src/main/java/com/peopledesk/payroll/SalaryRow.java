package com.peopledesk.payroll;

import com.peopledesk.employee.Employee;
import lombok.AllArgsConstructor;
import lombok.Getter;

import java.math.BigDecimal;

@Getter
@AllArgsConstructor
public class SalaryRow {
    private final Employee employee;
    /** null when no salary has been configured yet */
    private final BigDecimal grossSalary;
}
