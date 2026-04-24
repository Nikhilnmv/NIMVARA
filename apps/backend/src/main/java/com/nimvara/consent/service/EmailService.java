package com.nimvara.consent.service;

public interface EmailService {
    void sendVerificationCode(String toEmail, String code);
}
