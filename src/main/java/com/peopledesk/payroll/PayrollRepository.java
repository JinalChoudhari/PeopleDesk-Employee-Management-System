package com.peopledesk.payroll;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Optional;

public interface PayrollRepository extends JpaRepository<Payroll, Long> {

    Optional<Payroll> findByEmployeeIdAndPayMonth(Long employeeId, LocalDate payMonth);

    Page<Payroll> findByEmployeeIdOrderByPayMonthDesc(Long employeeId, Pageable pageable);

    @Query("""
            select p from Payroll p
            where (:month is null or p.payMonth = :month)
              and (:empId is null or p.employee.id = :empId)
            order by p.payMonth desc, p.employee.fullName asc
            """)
    Page<Payroll> search(@Param("month") LocalDate month, @Param("empId") Long empId, Pageable pageable);
}
