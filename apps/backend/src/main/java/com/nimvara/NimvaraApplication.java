package com.nimvara;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Nimvara — Smart Adaptive Learning Platform.
 *
 * <p>Main entry point for the Spring Boot monolith application.
 * This class bootstraps the entire application context including
 * web, security, JPA, and Thymeleaf auto-configuration.</p>
 *
 * @author Nimvara Team
 * @version 0.1.0-SNAPSHOT (MVP)
 */
@SpringBootApplication
@EnableScheduling
public class NimvaraApplication {

    public static void main(String[] args) {
        SpringApplication.run(NimvaraApplication.class, args);
    }
}
