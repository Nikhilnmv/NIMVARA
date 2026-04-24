package com.nimvara.user.service;

import com.nimvara.user.model.UserEntity;

/**
 * Interface for email sending services.
 * Allows switching between console (MVP) and SMTP (production) implementations.
 */
public interface EmailServiceInterface {
    
    /**
     * Send verification email to user with token link.
     */
    void sendVerificationEmail(UserEntity user, String token);
    
    /**
     * Send verification email to user with token link.
     * @param isResend true if this is a resend request
     */
    void sendVerificationEmail(UserEntity user, String token, boolean isResend);
}
