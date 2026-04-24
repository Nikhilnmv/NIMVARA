package com.nimvara.courses;

import com.nimvara.courses.model.Course;
import com.nimvara.courses.model.CoursePublishStatus;
import com.nimvara.courses.repository.CourseRepository;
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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Focused tests for the Day 4 admin course management slice.
 *
 * <p>Covers:
 * <ul>
 *   <li>Admin-only access restrictions</li>
 *   <li>Course list loading</li>
 *   <li>Course creation (happy path + validation)</li>
 *   <li>Course detail page</li>
 * </ul>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AdminCourseControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private CourseRepository courseRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @BeforeEach
    void setup() {
        // Ensure an admin user exists for tests that need the DB record
        if (userRepository.findByEmail("testadmin@nimvara.com").isEmpty()) {
            userRepository.save(UserEntity.builder()
                    .name("Test Admin")
                    .email("testadmin@nimvara.com")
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

    // ── Access Control ───────────────────────────────────────────────────

    @Test
    @DisplayName("Non-admin user gets 403 on admin course routes")
    @WithMockUser(username = "student@nimvara.com", roles = "STUDENT")
    void studentCannotAccessAdminCourses() throws Exception {
        mockMvc.perform(get("/admin/courses"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Unauthenticated user gets redirected to login")
    void unauthenticatedRedirectedToLogin() throws Exception {
        mockMvc.perform(get("/admin/courses"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    @Test
    @DisplayName("Admin user can access course list")
    @WithMockUser(username = "testadmin@nimvara.com", roles = "ADMIN")
    void adminCanAccessCourseList() throws Exception {
        mockMvc.perform(get("/admin/courses"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/courses/list"))
                .andExpect(model().attributeExists("courses"));
    }

    // ── Course Creation ──────────────────────────────────────────────────

    @Test
    @DisplayName("Admin can view create course form")
    @WithMockUser(username = "testadmin@nimvara.com", roles = "ADMIN")
    void adminCanViewCreateForm() throws Exception {
        mockMvc.perform(get("/admin/courses/new"))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/courses/new"))
                .andExpect(model().attributeExists("courseForm", "statuses"));
    }

    @Test
    @DisplayName("Course creation fails with blank title")
    @WithMockUser(username = "testadmin@nimvara.com", roles = "ADMIN")
    void createCourseFailsWithBlankTitle() throws Exception {
        mockMvc.perform(post("/admin/courses")
                        .with(csrf())
                        .param("title", "")
                        .param("publishStatus", "DRAFT"))
                .andExpect(status().isOk()) // re-renders form
                .andExpect(view().name("admin/courses/new"))
                .andExpect(model().attributeHasFieldErrors("courseForm", "title"));
    }

    @Test
    @DisplayName("Admin can create a course successfully")
    @WithMockUser(username = "testadmin@nimvara.com", roles = "ADMIN")
    void adminCanCreateCourse() throws Exception {
        mockMvc.perform(post("/admin/courses")
                        .with(csrf())
                        .param("title", "Test Course From Tests")
                        .param("shortDescription", "A test course")
                        .param("publishStatus", "DRAFT"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("/admin/courses/*"));
    }

    // ── Course Detail ────────────────────────────────────────────────────

    @Test
    @DisplayName("Admin can view course detail page")
    @WithMockUser(username = "testadmin@nimvara.com", roles = "ADMIN")
    void adminCanViewCourseDetail() throws Exception {
        // Ensure at least one course exists
        UserEntity admin = userRepository.findByEmail("testadmin@nimvara.com").orElseThrow();
        Course course = courseRepository.save(Course.builder()
                .createdByUserId(admin.getId())
                .title("Detail Test Course")
                .slug("detail-test-course")
                .publishStatus(CoursePublishStatus.DRAFT)
                .build());

        mockMvc.perform(get("/admin/courses/" + course.getId()))
                .andExpect(status().isOk())
                .andExpect(view().name("admin/courses/detail"))
                .andExpect(model().attributeExists("course"));
    }
}
