package com.nimvara.courses.service;

import com.nimvara.common.exception.ResourceNotFoundException;
import com.nimvara.courses.model.*;
import com.nimvara.courses.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Student-owned progress and assignment tracking.
 *
 * <p>Every mutation validates enrollment ownership. No admin-side data
 * is exposed from this service.</p>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class StudentProgressService {

    private final CourseEnrollmentRepository enrollmentRepository;
    private final CourseLessonProgressRepository lessonProgressRepository;
    private final CourseLessonRepository lessonRepository;
    private final CourseSectionRepository sectionRepository;
    private final CourseAssignmentRepository assignmentRepository;
    private final CourseAssignmentSubmissionRepository submissionRepository;

    // ── Lesson Progress ─────────────────────────────────────────────────

    /**
     * Toggles lesson completion for the enrolled student.
     * Creates a progress record if absent; flips the completed flag if present.
     * Automatically recalculates course-level progress.
     */
    @Transactional
    public void toggleLessonComplete(Long courseId, Long lessonId, Long userId) {
        CourseEnrollment enrollment = getEnrollment(courseId, userId);

        CourseLessonProgress progress = lessonProgressRepository
                .findByCourseEnrollmentIdAndCourseLessonId(enrollment.getId(), lessonId)
                .orElse(null);

        if (progress == null) {
            // First interaction: mark complete
            progress = CourseLessonProgress.builder()
                    .courseEnrollmentId(enrollment.getId())
                    .courseLessonId(lessonId)
                    .completed(true)
                    .completedAt(LocalDateTime.now())
                    .lastViewedAt(LocalDateTime.now())
                    .build();
            lessonProgressRepository.save(progress);
            log.info("[Progress] User {} completed lesson {} in course {}", userId, lessonId, courseId);
        } else {
            // Toggle
            boolean wasCompleted = Boolean.TRUE.equals(progress.getCompleted());
            progress.setCompleted(!wasCompleted);
            progress.setCompletedAt(wasCompleted ? null : LocalDateTime.now());
            progress.setLastViewedAt(LocalDateTime.now());
            lessonProgressRepository.save(progress);
            log.info("[Progress] User {} toggled lesson {} to {} in course {}",
                    userId, lessonId, !wasCompleted ? "COMPLETE" : "INCOMPLETE", courseId);
        }

        // Recalculate course-level progress
        recomputeCourseProgress(enrollment);
    }

    /**
     * Returns a map of lessonId → completed for the enrolled student.
     */
    public Map<Long, Boolean> getLessonProgressMap(Long enrollmentId) {
        return lessonProgressRepository.findByCourseEnrollmentId(enrollmentId)
                .stream()
                .collect(Collectors.toMap(
                        CourseLessonProgress::getCourseLessonId,
                        p -> Boolean.TRUE.equals(p.getCompleted())
                ));
    }

    // ── Assignment Submission ───────────────────────────────────────────

    /**
     * Submits or updates a text-based assignment submission.
     */
    @Transactional
    public void submitAssignment(Long courseId, Long assignmentId, Long userId, String submissionText) {
        CourseEnrollment enrollment = getEnrollment(courseId, userId);

        // Verify the assignment belongs to this course
        CourseAssignment assignment = assignmentRepository.findById(assignmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Assignment not found"));
        if (!assignment.getCourseId().equals(courseId)) {
            throw new SecurityException("Assignment does not belong to this course");
        }

        CourseAssignmentSubmission submission = submissionRepository
                .findByCourseAssignmentIdAndCourseEnrollmentId(assignmentId, enrollment.getId())
                .orElse(null);

        if (submission == null) {
            submission = CourseAssignmentSubmission.builder()
                    .courseAssignmentId(assignmentId)
                    .courseEnrollmentId(enrollment.getId())
                    .submissionText(submissionText)
                    .status(CourseAssignmentSubmissionStatus.SUBMITTED)
                    .submittedAt(LocalDateTime.now())
                    .build();
        } else {
            submission.setSubmissionText(submissionText);
            submission.setStatus(CourseAssignmentSubmissionStatus.SUBMITTED);
            submission.setSubmittedAt(LocalDateTime.now());
        }

        submissionRepository.save(submission);
        enrollment.setLastActivityAt(LocalDateTime.now());
        enrollmentRepository.save(enrollment);

        log.info("[Progress] User {} submitted assignment {} in course {}", userId, assignmentId, courseId);
    }

    /**
     * Returns a map of assignmentId → submission status string for the enrolled student.
     */
    public Map<Long, String> getAssignmentStatusMap(Long enrollmentId) {
        return submissionRepository.findByCourseEnrollmentIdOrderByUpdatedAtDesc(enrollmentId)
                .stream()
                .collect(Collectors.toMap(
                        CourseAssignmentSubmission::getCourseAssignmentId,
                        s -> s.getStatus().name()
                ));
    }

    /**
     * Loads a single assignment entity.
     */
    public CourseAssignment getAssignment(Long assignmentId) {
        return assignmentRepository.findById(assignmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Assignment not found"));
    }

    /**
     * Loads the student's submission for an assignment, or null if none.
     */
    public CourseAssignmentSubmission getSubmission(Long assignmentId, Long enrollmentId) {
        return submissionRepository
                .findByCourseAssignmentIdAndCourseEnrollmentId(assignmentId, enrollmentId)
                .orElse(null);
    }

    // ── Course-Level Progress ───────────────────────────────────────────

    /**
     * Computes personal course completion % from lesson progress.
     */
    public double computeProgressPercent(Long courseId, Long enrollmentId) {
        long totalLessons = countTotalLessons(courseId);
        if (totalLessons == 0) return 0.0;

        long completedLessons = lessonProgressRepository.countByCourseEnrollmentIdAndCompletedTrue(enrollmentId);
        return Math.round((double) completedLessons / totalLessons * 10000.0) / 100.0;
    }

    // ── Enrollment Helper ───────────────────────────────────────────────

    /**
     * Resolves the enrollment for a user/course pair.
     * @throws SecurityException if not enrolled
     */
    public CourseEnrollment getEnrollment(Long courseId, Long userId) {
        return enrollmentRepository.findByUserIdAndCourseId(userId, courseId)
                .orElseThrow(() -> new SecurityException("Access denied — enrollment required"));
    }

    // ── Private ─────────────────────────────────────────────────────────

    private void recomputeCourseProgress(CourseEnrollment enrollment) {
        long totalLessons = countTotalLessons(enrollment.getCourseId());
        if (totalLessons == 0) {
            enrollment.setProgressPercent(BigDecimal.ZERO);
        } else {
            long completed = lessonProgressRepository.countByCourseEnrollmentIdAndCompletedTrue(enrollment.getId());
            BigDecimal percent = BigDecimal.valueOf(completed)
                    .multiply(BigDecimal.valueOf(100))
                    .divide(BigDecimal.valueOf(totalLessons), 2, RoundingMode.HALF_UP);
            enrollment.setProgressPercent(percent);
        }
        enrollment.setLastActivityAt(LocalDateTime.now());
        enrollmentRepository.save(enrollment);
    }

    private long countTotalLessons(Long courseId) {
        List<CourseSection> sections = sectionRepository.findByCourseIdOrderBySortOrderAsc(courseId);
        long count = 0;
        for (CourseSection section : sections) {
            count += lessonRepository.findByCourseSectionIdOrderBySortOrderAsc(section.getId()).size();
        }
        return count;
    }
}
