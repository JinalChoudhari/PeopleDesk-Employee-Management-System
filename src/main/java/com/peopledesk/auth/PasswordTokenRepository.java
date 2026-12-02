package com.peopledesk.auth;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface PasswordTokenRepository extends JpaRepository<PasswordToken, Long> {
    Optional<PasswordToken> findByTokenHash(String tokenHash);
    List<PasswordToken> findByUserIdAndUsedFalse(Long userId);
    boolean existsByUserIdAndCreatedAtAfter(Long userId, LocalDateTime after);
}
