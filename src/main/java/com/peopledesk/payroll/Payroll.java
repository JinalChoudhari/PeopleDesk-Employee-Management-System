package com.peopledesk.payroll;

import com.peopledesk.employee.Employee;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** One payroll record (= one payslip) per employee per month. Net pay = gross salary - deductions. */
@Entity
@Table(name = "payroll")
@Getter
@Setter
public class Payroll {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "employee_id")
    private Employee employee;

    /** Always the first day of the month. */
    @Column(name = "pay_month", nullable = false)
    private LocalDate payMonth;

    @Column(name = "gross_salary", nullable = false, precision = 12, scale = 2)
    private BigDecimal grossSalary;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal deductions = BigDecimal.ZERO;

    @Column(name = "net_pay", nullable = false, precision = 12, scale = 2)
    private BigDecimal netPay;

    @Column(name = "deduction_notes")
    private String deductionNotes;

    @Column(name = "generated_by", nullable = false)
    private String generatedBy;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt = LocalDateTime.now();

    public String getMonthLabel() {
        return payMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy"));
    }
}
