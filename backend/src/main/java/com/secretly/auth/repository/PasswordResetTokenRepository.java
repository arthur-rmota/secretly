package com.secretly.auth.repository;

import com.secretly.auth.entity.PasswordResetToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;
import java.util.UUID;

public interface PasswordResetTokenRepository
        extends JpaRepository<PasswordResetToken, UUID> {

    Optional<PasswordResetToken> findByTokenHash(String tokenHash);

    Optional<PasswordResetToken> findByUserId(UUID userId);

    @Query("""
            SELECT t.user.id
            FROM PasswordResetToken t
            WHERE t.tokenHash = :tokenHash
            """)
    Optional<UUID> findUserIdByTokenHash(
            @Param("tokenHash") String tokenHash);
}