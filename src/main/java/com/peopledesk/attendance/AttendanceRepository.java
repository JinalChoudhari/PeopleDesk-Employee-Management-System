package com.peopledesk.attendance;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface AttendanceRepository extends JpaRepository<Attendance, Long> {

    Optional<Attendance> findByEmployeeIdAndWorkDate(Long employeeId, LocalDate date);

    List<Attendance> findByEmployeeIdAndWorkDateBetweenOrderByWorkDateDesc(Long employeeId, LocalDate from, LocalDate to);

    long countByWorkDateAndStatus(LocalDate date, AttendanceStatus status);

    long countByWorkDateAndCheckInIsNotNull(LocalDate date);

    @Query("""
            select a from Attendance a
            where a.workDate between :from and :to
              and (:empId is null or a.employee.id = :empId)
              and (:deptId is null or a.employee.department.id = :deptId)
              and (:status is null or a.status = :status)
            order by a.workDate desc, a.employee.fullName asc
            """)
    Page<Attendance> search(@Param("from") LocalDate from, @Param("to") LocalDate to,
                            @Param("empId") Long empId, @Param("deptId") Long deptId,
                            @Param("status") AttendanceStatus status, Pageable pageable);
}
