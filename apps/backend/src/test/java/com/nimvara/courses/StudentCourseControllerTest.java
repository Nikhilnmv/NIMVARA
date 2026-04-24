package com.nimvara.courses;

import com.nimvara.courses.model.*;
import com.nimvara.courses.repository.*;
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
 * Focused tests for the Day 6 student course experience slice.
 *
 * <p>Covers:
 * <ul>
 *   <li>Student access to course catalog and detail</li>
 *   <li>Enrollment flow</li>
 *   <li>Content access control (enrolled vs non-enrolled)</li>
 *   <li>Admin-only route protection</li>
 * </ul>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StudentCourseControllerTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private CourseRepository courseRepository;
    @Autowired private CourseSectionRepository sectionRepository;
    @Autowired private CourseLessonRepository lessonRepository;
    @Autowired private CourseContentItemRepository contentItemRepository;
    @Autowired private CourseEnrollmentRepository enrollmentRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    private Course testCourse;
    private CourseContentItem testItem;

    @BeforeEach
    void setup() {
        // Ensure test users exist
        if (userRepository.findByEmail("teststudent@nimvara.com").isEmpty()) {
            userRepository.save(UserEntity.builder()
                    .name("Test Student")
                    .email("teststudent@nimvara.com")
                    .passwordHash(passwordEncoder.encode("password123"))
                    .role(UserRole.STUDENT)
                    .age(18)
                    .jurisdiction(Jurisdiction.OTHER)
                    .parentalConsentApproved(true)
                    .emailVerified(true)
                    .enabled(true)
                    .build());
        }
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

        // Ensure a published test course exists with content
        UserEntity admin = userRepository.findByEmail("testadmin@nimvara.com").orElseThrow();
        if (courseRepository.findBySlug("day6-test-course").isEmpty()) {
            testCourse = courseRepository.save(Course.builder()
                    .createdByUserId(admin.getId())
                    .title("Day 6 Test Course")
                    .slug("day6-test-course")
                    .shortDescription("Test course for Day 6 student flow")
                    .publishStatus(CoursePublishStatus.PUBLISHED)
                    .build());

            CourseSection section = sectionRepository.save(CourseSection.builder()
                    .courseId(testCourse.getId())
                    .title("Test Section")
                    .sortOrder(1)
                    .build());

            CourseLesson lesson = lessonRepository.save(CourseLesson.builder()
                    .courseSectionId(section.getId())
                    .title("Test Lesson")
                    .sortOrder(1)
                    .build());

            testItem = contentItemRepository.save(CourseContentItem.builder()
                    .courseLessonId(lesson.getId())
                    .contentType(CourseContentType.TEXT)
                    .title("Test Content")
                    .contentText("Hello from Day 6 test")
                    .sortOrder(1)
                    .build());
        } else {
            testCourse = courseRepository.findBySlug("day6-test-course").orElseThrow();
            testItem = contentItemRepository.findAll().stream()
                    .filter(item -> item.getTitle().equals("Test Content"))
                    .findFirst().orElse(null);
        }
    }

    // ── Catalog ─────────────────────────────────────────────────────────

    @Test
    @DisplayName("Student can access the course catalog")
    @WithMockUser(username = "teststudent@nimvara.com", roles = "STUDENT")
    void studentCanAccessCatalog() throws Exception {
        mockMvc.perform(get("/courses"))
                .andExpect(status().isOk())
                .andExpect(view().name("courses/catalog"))
                .andExpect(model().attributeExists("courses"));
    }

    @Test
    @DisplayName("Unauthenticated user gets redirected from catalog")
    void unauthenticatedRedirectedFromCatalog() throws Exception {
        mockMvc.perform(get("/courses"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrlPattern("**/login"));
    }

    // ── Course Detail ───────────────────────────────────────────────────

    @Test
    @DisplayName("Student can view published course detail")
    @WithMockUser(username = "teststudent@nimvara.com", roles = "STUDENT")
    void studentCanViewCourseDetail() throws Exception {
        mockMvc.perform(get("/courses/" + testCourse.getId()))
                .andExpect(status().isOk())
                .andExpect(view().name("courses/detail"))
                .andExpect(model().attributeExists("course"));
    }

    // ── Enrollment ──────────────────────────────────────────────────────

    @Test
    @DisplayName("Student can enroll in a course")
    @WithMockUser(username = "teststudent@nimvara.com", roles = "STUDENT")
    void studentCanEnroll() throws Exception {
        // Clean up any existing enrollment
        UserEntity student = userRepository.findByEmail("teststudent@nimvara.com").orElseThrow();
        enrollmentRepository.findByUserIdAndCourseId(student.getId(), testCourse.getId())
                .ifPresent(enrollmentRepository::delete);

        mockMvc.perform(post("/courses/" + testCourse.getId() + "/enroll").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/courses/" + testCourse.getId()))
                .andExpect(flash().attributeExists("successMessage"));
    }

    // ── Content Access Control ──────────────────────────────────────────

    @Test
    @DisplayName("Non-enrolled student is redirected from content")
    @WithMockUser(username = "teststudent@nimvara.com", roles = "STUDENT")
    void nonEnrolledStudentBlockedFromContent() throws Exception {
        // Clean up any existing enrollment
        UserEntity student = userRepository.findByEmail("teststudent@nimvara.com").orElseThrow();
        enrollmentRepository.findByUserIdAndCourseId(student.getId(), testCourse.getId())
                .ifPresent(enrollmentRepository::delete);

        if (testItem != null) {
            mockMvc.perform(get("/courses/" + testCourse.getId() + "/content/" + testItem.getId()))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl("/courses/" + testCourse.getId()));
        }
    }

    @Test
    @DisplayName("Enrolled student can access content viewer")
    @WithMockUser(username = "teststudent@nimvara.com", roles = "STUDENT")
    void enrolledStudentCanAccessContent() throws Exception {
        UserEntity student = userRepository.findByEmail("teststudent@nimvara.com").orElseThrow();

        // Ensure enrollment
        if (!enrollmentRepository.existsByUserIdAndCourseId(student.getId(), testCourse.getId())) {
            enrollmentRepository.save(CourseEnrollment.builder()
                    .userId(student.getId())
                    .courseId(testCourse.getId())
                    .status(CourseEnrollmentStatus.ENROLLED)
                    .build());
        }

        if (testItem != null) {
            mockMvc.perform(get("/courses/" + testCourse.getId() + "/content/" + testItem.getId()))
                    .andExpect(status().isOk())
                    .andExpect(view().name("courses/viewer"))
                    .andExpect(model().attributeExists("item"));
        }
    }

    // ── Admin routes still protected ────────────────────────────────────

    @Test
    @DisplayName("Student cannot access admin course routes")
    @WithMockUser(username = "teststudent@nimvara.com", roles = "STUDENT")
    void studentCannotAccessAdminRoutes() throws Exception {
        mockMvc.perform(get("/admin/courses"))
                .andExpect(status().isForbidden());
    }
}
