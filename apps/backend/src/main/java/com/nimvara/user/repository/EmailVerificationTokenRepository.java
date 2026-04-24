package com.nimvara.user.repository;

import com.nimvara.user.model.EmailVerificationToken;
import com.nimvara.user.model.UserEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repository for {@link EmailVerificationToken} persistence operations.
 */
@Repository
public interface EmailVerificationTokenRepository extends JpaRepository<EmailVerificationToken, Long> {

    /**
     * Find token by token string.
     */
    Optional<EmailVerificationToken> findByToken(String token);

    /**
     * Find active token for a user.
     */
    Optional<EmailVerificationToken> findByUser(UserEntity user);

    /**
     * Delete all tokens for a user (used when generating new token).
     */
    void deleteByUser(UserEntity user);
}
