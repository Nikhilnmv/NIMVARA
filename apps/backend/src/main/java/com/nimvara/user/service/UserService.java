package com.nimvara.user.service;

import com.nimvara.auth.dto.SignupRequest;
import com.nimvara.consent.service.ConsentPolicy;
import com.nimvara.user.model.Jurisdiction;
import com.nimvara.user.model.UserEntity;
import com.nimvara.user.model.UserRole;
import com.nimvara.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final ConsentPolicy consentPolicy;
    private final EmailVerificationService emailVerificationService;
    private final EmailServiceInterface emailService;

    public boolean emailExists(String email) {
        return userRepository.existsByEmail(email);
    }

    public UserEntity createUser(SignupRequest request) {
        Jurisdiction jurisdiction = request.getJurisdiction() != null ? request.getJurisdiction() : Jurisdiction.OTHER;
        
        UserEntity user = UserEntity.builder()
                .name(request.getName())
                .email(request.getEmail())
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .role(UserRole.STUDENT)
                .age(request.getAge())
                .jurisdiction(jurisdiction)
                .parentalConsentApproved(false)
                .pointsBalance(0)
                .emailVerified(false)
                .enabled(false)
                .build();
        
        // If consent not required, auto-approve
        if (!consentPolicy.isConsentRequired(user)) {
            user.setParentalConsentApproved(true);
        }
        
        UserEntity savedUser = userRepository.save(user);
        log.info("Created new user with email: {}, consentRequired: {}, emailVerified: false, enabled: false", 
                 savedUser.getEmail(), consentPolicy.isConsentRequired(savedUser));
        
        // Generate verification token and send email
        try {
            var token = emailVerificationService.generateVerificationToken(savedUser);
            emailService.sendVerificationEmail(savedUser, token.getToken());
            log.info("Verification email sent to: {}", savedUser.getEmail());
        } catch (Exception e) {
            log.error("Failed to send verification email to: {}", savedUser.getEmail(), e);
            // Don't fail signup if email fails - user can request resend later
        }
        
        return savedUser;
    }
}
