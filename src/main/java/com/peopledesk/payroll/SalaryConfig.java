package com.peopledesk.payroll;

import com.peopledesk.employee.Employee;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** Admin-only basic salary per employee (kept apart from the employee profile). */
@Entity
@Table(name = "salary_configs")
@Getter
@Setter
public class SalaryConfig {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(optional = false)
    @JoinColumn(name = "employee_id")
    private Employee employee;

    @Column(name = "gross_salary", nullable = false, precision = 12, scale = 2)
    private BigDecimal grossSalary;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt = LocalDateTime.now();
}
