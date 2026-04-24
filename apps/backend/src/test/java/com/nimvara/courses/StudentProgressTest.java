package com.nimvara.courses;

import com.nimvara.courses.model.*;
import com.nimvara.courses.repository.*;
import com.nimvara.courses.service.StudentProgressService;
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

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Day 7 tests: student progress tracking and assignment submission.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class StudentProgressTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private CourseRepository courseRepository;
    @Autowired private CourseSectionRepository sectionRepository;
    @Autowired private CourseLessonRepository lessonRepository;
    @Autowired private CourseEnrollmentRepository enrollmentRepository;
    @Autowired private CourseLessonProgressRepository progressRepository;
    @Autowired private CourseAssignmentRepository assignmentRepository;
    @Autowired private CourseAssignmentSubmissionRepository submissionRepository;
    @Autowired private StudentProgressService progressService;
    @Autowired private PasswordEncoder passwordEncoder;

    private UserEntity student;
    private Course course;
    private CourseLesson lesson1;
    private CourseLesson lesson2;
    private CourseLesson lesson3;
    private CourseEnrollment enrollment;
    private CourseAssignment assignment;

    @BeforeEach
    void setup() {
        // Ensure test student
        student = userRepository.findByEmail("progresstest@nimvara.com").orElseGet(() ->
                userRepository.save(UserEntity.builder()
                        .name("Progress Test Student")
                        .email("progresstest@nimvara.com")
                        .passwordHash(passwordEncoder.encode("password123"))
                        .role(UserRole.STUDENT)
                        .age(18)
                        .jurisdiction(Jurisdiction.OTHER)
                        .parentalConsentApproved(true)
                        .emailVerified(true)
                        .enabled(true)
                        .build())
        );

        // Ensure test course with 3 lessons and 1 assignment
        course = courseRepository.findBySlug("day7-progress-test").orElseGet(() -> {
            UserEntity admin = userRepository.findByEmail("admin@nimvara.com")
                    .orElseGet(() -> userRepository.save(UserEntity.builder()
                            .name("Admin").email("admin@nimvara.com")
                            .passwordHash(passwordEncoder.encode("password123"))
                            .role(UserRole.ADMIN).age(30).jurisdiction(Jurisdiction.OTHER)
                            .parentalConsentApproved(true).emailVerified(true).enabled(true)
                            .build()));

            Course c = courseRepository.save(Course.builder()
                    .createdByUserId(admin.getId())
                    .title("Day 7 Progress Test Course")
                    .slug("day7-progress-test")
                    .shortDescription("Test course for progress tracking")
                    .publishStatus(CoursePublishStatus.PUBLISHED)
                    .build());

            CourseSection section = sectionRepository.save(CourseSection.builder()
                    .courseId(c.getId()).title("Test Section").sortOrder(1).build());

            lessonRepository.save(CourseLesson.builder()
                    .courseSectionId(section.getId()).title("Lesson A").sortOrder(1).build());
            lessonRepository.save(CourseLesson.builder()
                    .courseSectionId(section.getId()).title("Lesson B").sortOrder(2).build());
            lessonRepository.save(CourseLesson.builder()
                    .courseSectionId(section.getId()).title("Lesson C").sortOrder(3).build());

            assignmentRepository.save(CourseAssignment.builder()
                    .courseId(c.getId()).title("Test Assignment").maxPoints(100).build());

            return c;
        });

        // Reload lessons
        CourseSection section = sectionRepository.findByCourseIdOrderBySortOrderAsc(course.getId()).get(0);
        var lessons = lessonRepository.findByCourseSectionIdOrderBySortOrderAsc(section.getId());
        lesson1 = lessons.get(0);
        lesson2 = lessons.get(1);
        lesson3 = lessons.get(2);

        // Reload assignment
        assignment = assignmentRepository.findByCourseIdOrderByCreatedAtAsc(course.getId()).get(0);

        // Ensure enrollment
        enrollment = enrollmentRepository.findByUserIdAndCourseId(student.getId(), course.getId())
                .orElseGet(() -> enrollmentRepository.save(CourseEnrollment.builder()
                        .userId(student.getId())
                        .courseId(course.getId())
                        .status(CourseEnrollmentStatus.ENROLLED)
                        .build()));

        // Clean up progress and submissions from prior runs
        progressRepository.findByCourseEnrollmentId(enrollment.getId())
                .forEach(progressRepository::delete);
        submissionRepository.findByCourseEnrollmentIdOrderByUpdatedAtDesc(enrollment.getId())
                .forEach(submissionRepository::delete);
    }

    // ── Lesson Progress Service Tests ───────────────────────────────────

    @Test
    @DisplayName("Toggle lesson creates a progress record and marks complete")
    void toggleLessonCreatesRecord() {
        progressService.toggleLessonComplete(course.getId(), lesson1.getId(), student.getId());

        Map<Long, Boolean> map = progressService.getLessonProgressMap(enrollment.getId());
        assertThat(map).containsEntry(lesson1.getId(), true);
    }

    @Test
    @DisplayName("Toggle lesson twice unmarks completion")
    void toggleLessonTwiceUnmarks() {
        progressService.toggleLessonComplete(course.getId(), lesson1.getId(), student.getId());
        progressService.toggleLessonComplete(course.getId(), lesson1.getId(), student.getId());

        Map<Long, Boolean> map = progressService.getLessonProgressMap(enrollment.getId());
        assertThat(map).containsEntry(lesson1.getId(), false);
    }

    @Test
    @DisplayName("Progress percent computed correctly: 1/3 = 33.33%")
    void progressPercentComputed() {
        progressService.toggleLessonComplete(course.getId(), lesson1.getId(), student.getId());

        double percent = progressService.computeProgressPercent(course.getId(), enrollment.getId());
        assertThat(percent).isEqualTo(33.33);
    }

    @Test
    @DisplayName("Progress percent: 3/3 = 100%")
    void progressPercentFull() {
        progressService.toggleLessonComplete(course.getId(), lesson1.getId(), student.getId());
        progressService.toggleLessonComplete(course.getId(), lesson2.getId(), student.getId());
        progressService.toggleLessonComplete(course.getId(), lesson3.getId(), student.getId());

        double percent = progressService.computeProgressPercent(course.getId(), enrollment.getId());
        assertThat(percent).isEqualTo(100.0);
    }

    @Test
    @DisplayName("Non-enrolled user blocked from toggling lesson")
    void nonEnrolledBlocked() {
        UserEntity stranger = userRepository.findByEmail("stranger@nimvara.com").orElseGet(() ->
                userRepository.save(UserEntity.builder()
                        .name("Stranger").email("stranger@nimvara.com")
                        .passwordHash(passwordEncoder.encode("password123"))
                        .role(UserRole.STUDENT).age(20).jurisdiction(Jurisdiction.OTHER)
                        .parentalConsentApproved(true).emailVerified(true).enabled(true)
                        .build())
        );

        assertThrows(SecurityException.class, () ->
                progressService.toggleLessonComplete(course.getId(), lesson1.getId(), stranger.getId()));
    }

    // ── Assignment Submission Tests ─────────────────────────────────────

    @Test
    @DisplayName("Assignment submission persists")
    void assignmentSubmissionPersists() {
        progressService.submitAssignment(course.getId(), assignment.getId(), student.getId(), "My answer");

        Map<Long, String> statusMap = progressService.getAssignmentStatusMap(enrollment.getId());
        assertThat(statusMap).containsEntry(assignment.getId(), "SUBMITTED");

        CourseAssignmentSubmission sub = progressService.getSubmission(assignment.getId(), enrollment.getId());
        assertThat(sub).isNotNull();
        assertThat(sub.getSubmissionText()).isEqualTo("My answer");
    }

    @Test
    @DisplayName("Duplicate submission updates existing record")
    void duplicateSubmissionUpdates() {
        progressService.submitAssignment(course.getId(), assignment.getId(), student.getId(), "First answer");
        progressService.submitAssignment(course.getId(), assignment.getId(), student.getId(), "Updated answer");

        CourseAssignmentSubmission sub = progressService.getSubmission(assignment.getId(), enrollment.getId());
        assertThat(sub.getSubmissionText()).isEqualTo("Updated answer");
    }

    // ── Controller Tests ────────────────────────────────────────────────

    @Test
    @DisplayName("Enrolled student can toggle lesson via POST")
    @WithMockUser(username = "progresstest@nimvara.com", roles = "STUDENT")
    void enrolledStudentCanToggle() throws Exception {
        mockMvc.perform(post("/courses/" + course.getId() + "/lessons/" + lesson1.getId() + "/toggle").with(csrf()))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/courses/" + course.getId()));
    }

    @Test
    @DisplayName("Admin course list does NOT expose student completion")
    @WithMockUser(username = "admin@nimvara.com", roles = "ADMIN")
    void adminRouteNoCompletionData() throws Exception {
        mockMvc.perform(get("/admin/courses"))
                .andExpect(status().isOk())
                .andExpect(model().attributeDoesNotExist("lessonProgressMap"))
                .andExpect(model().attributeDoesNotExist("assignmentStatusMap"));
    }
}
