package com.peopledesk.task;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface TaskRepository extends JpaRepository<Task, Long> {

    long countByStatus(TaskStatus status);

    long countByAssignedToIdAndStatusNot(Long employeeId, TaskStatus status);

    @Query("select count(t) from Task t where t.status <> com.peopledesk.task.TaskStatus.COMPLETED and t.dueDate < :today")
    long countOverdue(@Param("today") LocalDate today);

    List<Task> findTop5ByAssignedToIdAndStatusNotOrderByDueDateAsc(Long employeeId, TaskStatus status);

    List<Task> findByStatusNotAndDueDateLessThanEqual(TaskStatus status, LocalDate date);

    @Query("""
            select t from Task t
            where (:empId is null or t.assignedTo.id = :empId)
              and (:deptId is null or t.assignedTo.department.id = :deptId)
              and (:status is null or t.status = :status)
              and (:priority is null or t.priority = :priority)
              and (:dueFrom is null or t.dueDate >= :dueFrom)
              and (:dueTo is null or t.dueDate <= :dueTo)
              and (:overdueOnly = false or (t.status <> com.peopledesk.task.TaskStatus.COMPLETED and t.dueDate < :today))
            order by t.dueDate asc, t.id desc
            """)
    Page<Task> search(@Param("empId") Long empId, @Param("deptId") Long deptId,
                      @Param("status") TaskStatus status, @Param("priority") TaskPriority priority,
                      @Param("dueFrom") LocalDate dueFrom, @Param("dueTo") LocalDate dueTo,
                      @Param("overdueOnly") boolean overdueOnly, @Param("today") LocalDate today,
                      Pageable pageable);
}
