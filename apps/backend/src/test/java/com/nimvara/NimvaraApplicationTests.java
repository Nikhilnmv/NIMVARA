package com.nimvara;

import com.nimvara.user.model.Jurisdiction;
import com.nimvara.user.model.UserEntity;
import com.nimvara.user.model.UserRole;
import com.nimvara.user.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class NimvaraApplicationTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Test
    void contextLoads() {
        // Verifies the Spring application context loads without errors
    }

    @Test
    void homePageRenders() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Master your focus. Build momentum that shows.")));
    }

    @Test
    @Transactional
    void dashboardRendersForAuthenticatedUser() throws Exception {
        String email = "dashboard-test-" + UUID.randomUUID() + "@example.com";
        userRepository.save(UserEntity.builder()
                .name("Dashboard Test User")
                .email(email)
                .passwordHash("ignored-for-mock-user")
                .role(UserRole.STUDENT)
                .age(21)
                .jurisdiction(Jurisdiction.OTHER)
                .parentalConsentApproved(true)
                .pointsBalance(0)
                .build());

        mockMvc.perform(get("/dashboard").with(user(email).roles("STUDENT")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Dashboard")));
    }
}
