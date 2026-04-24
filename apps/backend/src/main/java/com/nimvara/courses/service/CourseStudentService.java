package com.nimvara.courses.service;

import com.nimvara.common.exception.ResourceNotFoundException;
import com.nimvara.courses.dto.admin.content.ContentTreeViewModel;
import com.nimvara.courses.dto.student.StudentCourseDetailView;
import com.nimvara.courses.dto.student.StudentCourseListItem;
import com.nimvara.courses.model.*;
import com.nimvara.courses.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * Student-facing service for course browsing, enrollment, and content access.
 *
 * <p>Follows the V2 service conventions established in Day 4:
 * <ul>
 *   <li>Constructor injection via {@code @RequiredArgsConstructor}</li>
 *   <li>{@code @Transactional} on mutations only</li>
 *   <li>Returns DTOs — controllers never see raw entities</li>
 *   <li>Enrollment checks enforced here, not in controllers</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CourseStudentService {

    private final CourseRepository courseRepository;
    private final CourseEnrollmentRepository enrollmentRepository;
    private final CourseRatingRepository ratingRepository;
    private final CourseContentItemRepository contentItemRepository;
    private final CourseContentAdminService contentAdminService;
    private final StudentProgressService progressService;

    // ── Catalog ─────────────────────────────────────────────────────────

    /**
     * Lists all PUBLISHED courses for the student catalog.
     * Marks each item with the current student's enrollment state and progress.
     */
    public List<StudentCourseListItem> listPublishedCourses(Long userId) {
        return courseRepository.findByPublishStatusOrderByCreatedAtDesc(CoursePublishStatus.PUBLISHED)
                .stream()
                .map(course -> toListItem(course, userId))
                .toList();
    }

    // ── Course Detail ───────────────────────────────────────────────────

    /**
     * Loads a student-facing course detail view.
     * Content tree and progress data are only included if the student is enrolled.
     *
     * @throws ResourceNotFoundException if course not found or not PUBLISHED
     */
    public StudentCourseDetailView getCourseDetail(Long courseId, Long userId) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResourceNotFoundException("Course not found"));

        if (course.getPublishStatus() != CoursePublishStatus.PUBLISHED) {
            throw new ResourceNotFoundException("Course not available");
        }

        boolean enrolled = enrollmentRepository.existsByUserIdAndCourseId(userId, courseId);
        long enrollmentCount = enrollmentRepository.countByCourseId(courseId);
        double avgRating = ratingRepository.averageRatingByCourseId(courseId);
        long ratingCount = ratingRepository.countByCourseId(courseId);

        ContentTreeViewModel contentTree = null;
        double progressPercent = 0.0;
        Long enrollmentId = null;
        Map<Long, Boolean> lessonProgressMap = Collections.emptyMap();
        Map<Long, String> assignmentStatusMap = Collections.emptyMap();

        if (enrolled) {
            contentTree = contentAdminService.getCourseContentTree(courseId);

            CourseEnrollment enrollment = enrollmentRepository.findByUserIdAndCourseId(userId, courseId).orElse(null);
            if (enrollment != null) {
                enrollmentId = enrollment.getId();
                progressPercent = progressService.computeProgressPercent(courseId, enrollment.getId());
                lessonProgressMap = progressService.getLessonProgressMap(enrollment.getId());
                assignmentStatusMap = progressService.getAssignmentStatusMap(enrollment.getId());
            }
        }

        return StudentCourseDetailView.builder()
                .id(course.getId())
                .title(course.getTitle())
                .slug(course.getSlug())
                .shortDescription(course.getShortDescription())
                .description(course.getDescription())
                .avgRating(avgRating)
                .ratingCount(ratingCount)
                .enrollmentCount(enrollmentCount)
                .enrolled(enrolled)
                .enrollmentId(enrollmentId)
                .progressPercent(progressPercent)
                .lessonProgressMap(lessonProgressMap)
                .assignmentStatusMap(assignmentStatusMap)
                .contentTree(contentTree)
                .build();
    }

    // ── Enrollment ──────────────────────────────────────────────────────

    /**
     * Enrolls a student in a published course.
     * Prevents duplicate enrollment.
     *
     * @throws ResourceNotFoundException if course not found or not PUBLISHED
     * @throws IllegalStateException if already enrolled
     */
    @Transactional
    public void enrollStudent(Long courseId, Long userId) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResourceNotFoundException("Course not found"));

        if (course.getPublishStatus() != CoursePublishStatus.PUBLISHED) {
            throw new ResourceNotFoundException("Course not available for enrollment");
        }

        if (enrollmentRepository.existsByUserIdAndCourseId(userId, courseId)) {
            throw new IllegalStateException("Already enrolled in this course");
        }

        CourseEnrollment enrollment = CourseEnrollment.builder()
                .userId(userId)
                .courseId(courseId)
                .status(CourseEnrollmentStatus.ENROLLED)
                .build();

        enrollmentRepository.save(enrollment);
        log.info("[CourseStudent] User {} enrolled in course {} ('{}')", userId, courseId, course.getTitle());
    }

    /**
     * Checks whether a student is enrolled in a course.
     */
    public boolean isEnrolled(Long courseId, Long userId) {
        return enrollmentRepository.existsByUserIdAndCourseId(userId, courseId);
    }

    // ── Content Access ──────────────────────────────────────────────────

    /**
     * Loads a single content item for rendering/download.
     * Does NOT check enrollment; callers must verify enrollment first.
     *
     * @throws ResourceNotFoundException if item not found
     */
    public CourseContentItem getContentItem(Long itemId) {
        return contentItemRepository.findById(itemId)
                .orElseThrow(() -> new ResourceNotFoundException("Content item not found"));
    }

    /**
     * Validates that a student is enrolled in the given course.
     *
     * @throws SecurityException if not enrolled
     */
    public void validateEnrolledAccess(Long courseId, Long userId) {
        if (!enrollmentRepository.existsByUserIdAndCourseId(userId, courseId)) {
            throw new SecurityException("Access denied — enrollment required");
        }
    }

    // ── Private helpers ─────────────────────────────────────────────────

    private StudentCourseListItem toListItem(Course course, Long userId) {
        boolean enrolled = enrollmentRepository.existsByUserIdAndCourseId(userId, course.getId());
        long enrollmentCount = enrollmentRepository.countByCourseId(course.getId());
        double avgRating = ratingRepository.averageRatingByCourseId(course.getId());
        long ratingCount = ratingRepository.countByCourseId(course.getId());

        double progressPercent = 0.0;
        if (enrolled) {
            CourseEnrollment enrollment = enrollmentRepository.findByUserIdAndCourseId(userId, course.getId()).orElse(null);
            if (enrollment != null) {
                progressPercent = enrollment.getProgressPercent() != null
                        ? enrollment.getProgressPercent().doubleValue() : 0.0;
            }
        }

        return StudentCourseListItem.builder()
                .id(course.getId())
                .title(course.getTitle())
                .shortDescription(course.getShortDescription())
                .avgRating(avgRating)
                .ratingCount(ratingCount)
                .enrollmentCount(enrollmentCount)
                .enrolled(enrolled)
                .progressPercent(progressPercent)
                .build();
    }
}
