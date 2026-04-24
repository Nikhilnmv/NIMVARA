package com.nimvara.consent.service;

import com.nimvara.consent.model.ConsentRequestStatus;
import com.nimvara.consent.model.ParentalConsentRequest;
import com.nimvara.consent.repository.ParentalConsentRequestRepository;
import com.nimvara.user.model.UserEntity;
import com.nimvara.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Optional;

@Service
@RequiredArgsConstructor
@Slf4j
public class ParentalConsentService {

    private final ParentalConsentRequestRepository requestRepository;
    private final UserRepository userRepository;
    private final EmailService emailService;
    private final PasswordEncoder passwordEncoder;
    private final SecureRandom secureRandom = new SecureRandom();

    @Transactional
    public String createRequest(Long userId, String parentEmail) {
        String code = generateVerificationCode();
        String hash = hashCode(code);
        
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime expiry = now.plusMinutes(15);
        
        // Overwrite existing pending request
        Optional<ParentalConsentRequest> existing = requestRepository.findByUserIdAndStatus(userId, ConsentRequestStatus.PENDING);
        existing.ifPresent(requestRepository::delete);
        
        ParentalConsentRequest request = ParentalConsentRequest.builder()
                .userId(userId)
                .parentEmail(parentEmail)
                .tokenHash(hash)
                .expiresAt(expiry)
                .status(ConsentRequestStatus.PENDING)
                .build();
        
        requestRepository.save(request);
        emailService.sendVerificationCode(parentEmail, code);
        
        log.info("Created consent request for userId={}, parentEmail={}", userId, parentEmail);
        return code;
    }

    @Transactional
    public boolean verifyCode(Long userId, String code) {
        Optional<ParentalConsentRequest> requestOpt = requestRepository.findByUserIdAndStatus(userId, ConsentRequestStatus.PENDING);
        
        if (requestOpt.isEmpty()) {
            log.warn("No pending consent request for userId={}", userId);
            return false;
        }
        
        ParentalConsentRequest request = requestOpt.get();
        
        if (isRequestExpired(request)) {
            request.setStatus(ConsentRequestStatus.EXPIRED);
            requestRepository.save(request);
            log.warn("Consent request expired for userId={}", userId);
            return false;
        }
        
        if (!passwordEncoder.matches(code, request.getTokenHash())) {
            log.warn("Invalid verification code for userId={}", userId);
            return false;
        }
        
        // Mark request as verified
        request.setStatus(ConsentRequestStatus.VERIFIED);
        request.setVerifiedAt(LocalDateTime.now());
        requestRepository.save(request);
        
        // Update user consent approval
        UserEntity user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalStateException("User not found"));
        user.setParentalConsentApproved(true);
        userRepository.save(user);
        
        log.info("Consent verified for userId={}", userId);
        return true;
    }

    public boolean isRequestExpired(ParentalConsentRequest request) {
        return LocalDateTime.now().isAfter(request.getExpiresAt());
    }

    public String generateVerificationCode() {
        int code = 100000 + secureRandom.nextInt(900000);
        return String.valueOf(code);
    }

    public String hashCode(String code) {
        return passwordEncoder.encode(code);
    }
}
