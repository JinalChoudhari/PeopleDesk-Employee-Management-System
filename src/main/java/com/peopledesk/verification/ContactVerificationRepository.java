package com.peopledesk.verification;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface ContactVerificationRepository extends JpaRepository<ContactVerification, Long> {

    Optional<ContactVerification> findTopByRequestedByIdAndChannelAndTargetOrderByCreatedAtDesc(Long actorId, String channel, String target);

    long countByChannelAndTargetAndCreatedAtAfter(String channel, String target, LocalDateTime after);

    long countByRequestedByIdAndCreatedAtAfter(Long actorId, LocalDateTime after);

    /** Verified, not yet used for a save, and not too old. */
    @Query("""
            select v from ContactVerification v
            where v.requestedBy.id = :actor and v.channel = :channel and v.target = :target
              and v.verified = true and v.consumed = false and v.verifiedAt > :after
            order by v.verifiedAt desc
            """)
    List<ContactVerification> findUsable(@Param("actor") Long actor, @Param("channel") String channel,
                                         @Param("target") String target, @Param("after") LocalDateTime after);
}
