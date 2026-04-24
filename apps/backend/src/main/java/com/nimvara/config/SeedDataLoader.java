package com.nimvara.config;

import com.nimvara.user.model.Jurisdiction;
import com.nimvara.user.model.UserEntity;
import com.nimvara.user.model.UserRole;
import com.nimvara.user.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Minimal user seed for local development.
 *
 * <p>This seed ensures an admin user exists so you can log in, but no longer creates dummy data.</p>
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class SeedDataLoader implements CommandLineRunner {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.seed.enabled:false}")
    private boolean seedEnabled;

    @Override
    public void run(String... args) {
        if (!seedEnabled) {
            log.info("[SeedData] Seed data is DISABLED (app.seed.enabled=false)");
            return;
        }

        log.info("========================================================");
        log.info("  Nimvara SeedDataLoader — Checking default admin user...");
        log.info("========================================================");

        seedUsers();

        log.info("========================================================");
        log.info("  Default admin loading complete.");
        log.info("========================================================");
    }

    private void seedUsers() {
        String commonPassword = passwordEncoder.encode("password123");

        UserEntity admin = ensureUser(
                "Nimvara Admin",
                "admin@nimvara.com",
                commonPassword,
                UserRole.ADMIN,
                30,
                Jurisdiction.US,
                true
        );

        log.info("[SeedData] ✅ Default admin user ready: admin(id={})", admin.getId());
        log.info("[SeedData] 🔑 Credentials: admin@nimvara.com / password123");
    }

    private UserEntity ensureUser(String name,
                                  String email,
                                  String passwordHash,
                                  UserRole role,
                                  Integer age,
                                  Jurisdiction jurisdiction,
                                  boolean parentalConsentApproved) {
        return userRepository.findByEmail(email)
                .orElseGet(() -> userRepository.save(UserEntity.builder()
                        .name(name)
                        .email(email)
                        .passwordHash(passwordHash)
                        .role(role)
                        .age(age)
                        .jurisdiction(jurisdiction)
                        .parentalConsentApproved(parentalConsentApproved)
                        .pointsBalance(0)
                        .emailVerified(true)
                        .enabled(true)
                        .build()));
    }
}
