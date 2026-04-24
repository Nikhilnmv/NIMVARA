package com.nimvara.consent.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

@Service("consentConsoleEmailService")
@ConditionalOnProperty(name = "app.email.mode", havingValue = "console")
@Slf4j
public class ConsoleEmailService implements EmailService {

    @Override
    public void sendVerificationCode(String toEmail, String code) {
        log.info("========================================================");
        log.info("  PARENTAL CONSENT VERIFICATION EMAIL");
        log.info("========================================================");
        log.info("  To: {}", toEmail);
        log.info("  Verification Code: {}", code);
        log.info("  Valid for: 15 minutes");
        log.info("========================================================");
        
        System.out.println("\n========================================================");
        System.out.println("  PARENTAL CONSENT VERIFICATION EMAIL");
        System.out.println("========================================================");
        System.out.println("  To: " + toEmail);
        System.out.println("  Verification Code: " + code);
        System.out.println("  Valid for: 15 minutes");
        System.out.println("========================================================\n");
    }
}
