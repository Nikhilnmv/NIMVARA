package com.nimvara.user.service;

import com.nimvara.user.model.EmailVerificationToken;
import com.nimvara.user.model.UserEntity;
import com.nimvara.user.repository.EmailVerificationTokenRepository;
import com.nimvara.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;

/**
 * Service for email verification token management and user account activation.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class EmailVerificationService {

    private final EmailVerificationTokenRepository tokenRepository;
    private final UserRepository userRepository;
    private final EmailServiceInterface emailService;

    private static final int TOKEN_EXPIRY_HOURS = 24;
    private static final int RESEND_COOLDOWN_SECONDS = 60;

    /**
     * Generate a new verification token for a user.
     * Invalidates any existing tokens for the user.
     */
    @Transactional
    public EmailVerificationToken generateVerificationToken(UserEntity user) {
        // Delete any existing tokens for this user
        tokenRepository.deleteByUser(user);

        // Generate new token
        String tokenString = UUID.randomUUID().toString();
        LocalDateTime expiryDate = LocalDateTime.now().plusHours(TOKEN_EXPIRY_HOURS);

        EmailVerificationToken token = EmailVerificationToken.builder()
                .token(tokenString)
                .user(user)
                .expiryDate(expiryDate)
                .isUsed(false)
                .build();

        EmailVerificationToken saved = tokenRepository.save(token);

        // Update user's verification sent timestamp
        user.setVerificationSentAt(LocalDateTime.now());
        userRepository.save(user);

        log.info("Generated verification token for user {}: token expires at {}", 
                 user.getEmail(), expiryDate);

        return saved;
    }

    /**
     * Validate a token string and return the token if valid.
     * Returns empty if token not found, expired, or already used.
     */
    public Optional<EmailVerificationToken> validateToken(String tokenString) {
        Optional<EmailVerificationToken> tokenOpt = tokenRepository.findByToken(tokenString);

        if (tokenOpt.isEmpty()) {
            log.warn("Token not found: {}", tokenString);
            return Optional.empty();
        }

        EmailVerificationToken token = tokenOpt.get();

        if (token.getIsUsed()) {
            log.warn("Token already used: {}", tokenString);
            return Optional.empty();
        }

        if (token.isExpired()) {
            log.warn("Token expired: {} (expired at {})", tokenString, token.getExpiryDate());
            return Optional.empty();
        }

        return Optional.of(token);
    }

    /**
     * Mark token as used and enable the user account.
     */
    @Transactional
    public void markTokenAsUsedAndEnableUser(EmailVerificationToken token) {
        // Mark token as used
        token.setIsUsed(true);
        token.setVerifiedAt(LocalDateTime.now());
        tokenRepository.save(token);

        // Enable user account
        UserEntity user = token.getUser();
        user.setEmailVerified(true);
        user.setEnabled(true);
        userRepository.save(user);

        log.info("User {} verified and enabled", user.getEmail());
    }

    /**
     * Check if a token is expired.
     */
    public boolean isTokenExpired(EmailVerificationToken token) {
        return token.isExpired();
    }

    /**
     * Regenerate token for a user (invalidates old token).
     */
    @Transactional
    public EmailVerificationToken regenerateToken(UserEntity user) {
        log.info("Regenerating verification token for user {}", user.getEmail());
        return generateVerificationToken(user);
    }

    /**
     * Get active token for a user.
     */
    public Optional<EmailVerificationToken> getActiveToken(UserEntity user) {
        return tokenRepository.findByUser(user);
    }
    
    /**
     * Resend verification email for a user by email address.
     * Returns true if email was sent, false if user not found or already verified.
     * Throws exception if rate limit exceeded.
     */
    @Transactional
    public boolean resendVerificationEmail(String email) {
        Optional<UserEntity> userOpt = userRepository.findByEmail(email);
        
        if (userOpt.isEmpty()) {
            log.warn("Resend verification failed: user not found with email {}", email);
            return false;
        }
        
        UserEntity user = userOpt.get();
        
        // Check if already verified
        if (user.getEmailVerified() && user.getEnabled()) {
            log.info("User {} already verified, skipping resend", email);
            return false;
        }
        
        // Check rate limiting
        if (user.getLastVerificationResentAt() != null) {
            long secondsSinceLastResend = java.time.Duration.between(
                user.getLastVerificationResentAt(), 
                LocalDateTime.now()
            ).getSeconds();
            
            if (secondsSinceLastResend < RESEND_COOLDOWN_SECONDS) {
                long remainingSeconds = RESEND_COOLDOWN_SECONDS - secondsSinceLastResend;
                log.warn("Rate limit exceeded for user {}. {} seconds remaining", email, remainingSeconds);
                throw new IllegalStateException(
                    String.format("Please wait %d seconds before requesting another verification email.", remainingSeconds)
                );
            }
        }
        
        // Generate new token and send email
        EmailVerificationToken token = regenerateToken(user);
        emailService.sendVerificationEmail(user, token.getToken(), true);
        
        // Update rate limiting timestamp
        user.setLastVerificationResentAt(LocalDateTime.now());
        userRepository.save(user);
        
        log.info("Resent verification email to {}", email);
        return true;
    }
}
