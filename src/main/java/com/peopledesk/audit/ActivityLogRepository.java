package com.peopledesk.audit;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ActivityLogRepository extends JpaRepository<ActivityLog, Long> {

    @Query("""
            select l from ActivityLog l
            where (:action is null or l.action = :action)
              and (:actor is null or lower(l.actor) like :actor)
            order by l.createdAt desc, l.id desc
            """)
    Page<ActivityLog> search(@Param("action") String action, @Param("actor") String actor, Pageable pageable);

    @Query("select distinct l.action from ActivityLog l order by l.action")
    List<String> distinctActions();
}
