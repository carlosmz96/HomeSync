package com.homesync.identity.repository;

import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.homesync.identity.entity.EmailVerificationToken;

public interface EmailVerificationTokenRepository extends JpaRepository<EmailVerificationToken, UUID> {

    Optional<EmailVerificationToken> findByTokenHashAndConsumedAtIsNull(String tokenHash);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE EmailVerificationToken t
            SET t.consumedAt = :now
            WHERE t.tokenHash = :tokenHash
              AND t.consumedAt IS NULL
              AND t.expiresAt > :now
            """)
    int consumeIfValid(
            @Param("tokenHash") String tokenHash,
            @Param("now") OffsetDateTime now);

    @Query("""
            SELECT t.userId
            FROM EmailVerificationToken t
            WHERE t.tokenHash = :tokenHash
              AND t.consumedAt IS NULL
            """)
    Optional<UUID> findUserIdByTokenHash(@Param("tokenHash") String tokenHash);

}
