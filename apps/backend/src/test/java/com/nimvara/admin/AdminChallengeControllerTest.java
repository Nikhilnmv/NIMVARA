package com.nimvara.admin;

import com.nimvara.user.model.Jurisdiction;
import com.nimvara.user.model.UserEntity;
import com.nimvara.user.model.UserRole;
import com.nimvara.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminChallengeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setup() {
        if (userRepository.findByEmail("challengeadmin@nimvara.com").isEmpty()) {
            userRepository.save(UserEntity.builder()
                    .name("Challenge Admin")
                    .email("challengeadmin@nimvara.com")
                    .passwordHash(passwordEncoder.encode("password123"))
                    .role(UserRole.ADMIN)
                    .age(30)
                    .jurisdiction(Jurisdiction.OTHER)
                    .parentalConsentApproved(true)
                    .emailVerified(true)
                    .enabled(true)
                    .build());
        }
    }

    @Test
    @DisplayName("Admin can open challenge list")
    @WithMockUser(username = "challengeadmin@nimvara.com", roles = "ADMIN")
    void adminCanOpenChallengeList() throws Exception {
        mockMvc.perform(get("/admin/challenges"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/challenges/index"))
                .andExpect(model().attributeExists("challenges"));
    }

    @Test
    @DisplayName("Admin challenge form rejects invalid engagement threshold rules")
    @WithMockUser(username = "challengeadmin@nimvara.com", roles = "ADMIN")
    void adminChallengeFormRejectsInvalidRulePayload() throws Exception {
        mockMvc.perform(post("/admin/challenges")
                        .with(csrf())
                        .param("title", "Engagement gate")
                        .param("description", "Need strong engagement")
                        .param("challengeType", "ENGAGEMENT_THRESHOLD")
                        .param("targetValue", "80")
                        .param("pointsReward", "100")
                        .param("windowDays", "7")
                        .param("minAverageEngagement", "85"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/challenges/form"))
                .andExpect(model().attributeHasFieldErrors("challengeForm", "minSessions"));
    }

    @Test
    @DisplayName("Admin can create a consecutive days challenge")
    @WithMockUser(username = "challengeadmin@nimvara.com", roles = "ADMIN")
    void adminCanCreateConsecutiveDaysChallenge() throws Exception {
        mockMvc.perform(post("/admin/challenges")
                        .with(csrf())
                        .param("title", "Streak Builder")
                        .param("description", "Stay consistent")
                        .param("challengeType", "CONSECUTIVE_DAYS")
                        .param("targetValue", "3")
                        .param("pointsReward", "120")
                        .param("windowDays", "7")
                        .param("targetDays", "3")
                        .param("minMinutesPerDay", "20")
                        .param("active", "true"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/challenges"));
    }
}
