package com.peopledesk.employee;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface EmployeeRepository extends JpaRepository<Employee, Long> {

    boolean existsByEmployeeCodeIgnoreCase(String code);
    boolean existsByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCaseAndIdNot(String email, Long id);

    long countByStatus(EmploymentStatus status);
    long countByDepartmentIdAndStatus(Long departmentId, EmploymentStatus status);

    List<Employee> findByStatusOrderByFullNameAsc(EmploymentStatus status);

    @Query("select coalesce(max(e.id), 0) from Employee e")
    long maxId();

    @Query("""
            select e from Employee e
            where e.status = com.peopledesk.employee.EmploymentStatus.ACTIVE
              and e.id not in (select u.employee.id from AppUser u where u.employee is not null)
            order by e.fullName
            """)
    List<Employee> findActiveWithoutAccount();

    @Query("""
            select e from Employee e
            where (:q is null or lower(e.fullName) like :q or lower(e.employeeCode) like :q)
              and (:deptId is null or e.department.id = :deptId)
              and (:designation is null or lower(e.designation) like :designation)
              and (:status is null or e.status = :status)
            """)
    Page<Employee> search(@Param("q") String q, @Param("deptId") Long deptId,
                          @Param("designation") String designation,
                          @Param("status") EmploymentStatus status, Pageable pageable);
}
