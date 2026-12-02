package com.peopledesk.leave;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;

public interface LeaveRequestRepository extends JpaRepository<LeaveRequest, Long> {

    long countByStatus(LeaveStatus status);

    @Query("""
            select count(l) > 0 from LeaveRequest l
            where l.employee.id = :empId
              and l.status in (com.peopledesk.leave.LeaveStatus.PENDING, com.peopledesk.leave.LeaveStatus.APPROVED)
              and l.startDate <= :end and l.endDate >= :start
            """)
    boolean existsOverlap(@Param("empId") Long empId, @Param("start") LocalDate start, @Param("end") LocalDate end);

    @Query("""
            select coalesce(sum(l.days), 0) from LeaveRequest l
            where l.employee.id = :empId and l.leaveType = :type
              and l.status = :status
              and l.startDate between :from and :to
            """)
    long sumDays(@Param("empId") Long empId, @Param("type") LeaveType type, @Param("status") LeaveStatus status,
                 @Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("""
            select l from LeaveRequest l
            where (:empId is null or l.employee.id = :empId)
              and (:status is null or l.status = :status)
              and (:type is null or l.leaveType = :type)
              and (:from is null or l.endDate >= :from)
              and (:to is null or l.startDate <= :to)
            order by l.createdAt desc
            """)
    Page<LeaveRequest> search(@Param("empId") Long empId, @Param("status") LeaveStatus status,
                              @Param("type") LeaveType type, @Param("from") LocalDate from,
                              @Param("to") LocalDate to, Pageable pageable);
}
