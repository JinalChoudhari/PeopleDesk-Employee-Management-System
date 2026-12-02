package com.peopledesk.payroll;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SalaryConfigRepository extends JpaRepository<SalaryConfig, Long> {
    Optional<SalaryConfig> findByEmployeeId(Long employeeId);
}
