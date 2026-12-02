package com.peopledesk.notification;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface AnnouncementRepository extends JpaRepository<Announcement, Long> {

    Page<Announcement> findAllByOrderByCreatedAtDesc(Pageable pageable);

    List<Announcement> findTop3ByOrderByCreatedAtDesc();

    /** Company-wide announcements plus those for the given department. */
    @Query("""
            select a from Announcement a
            where a.department is null or a.department.id = :deptId
            order by a.createdAt desc
            """)
    Page<Announcement> findVisibleTo(@Param("deptId") Long deptId, Pageable pageable);

    @Query("""
            select a from Announcement a
            where a.department is null or a.department.id = :deptId
            order by a.createdAt desc
            """)
    List<Announcement> findRecentVisibleTo(@Param("deptId") Long deptId, Pageable pageable);
}
