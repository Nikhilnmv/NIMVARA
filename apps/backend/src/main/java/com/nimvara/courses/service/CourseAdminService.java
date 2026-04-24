package com.nimvara.courses.service;

import com.nimvara.common.exception.ResourceNotFoundException;
import com.nimvara.courses.dto.AdminCourseDetailView;
import com.nimvara.courses.dto.AdminCourseListItem;
import com.nimvara.courses.dto.CourseForm;
import com.nimvara.courses.model.Course;
import com.nimvara.courses.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Service layer for admin course management.
 *
 * <p><strong>Reference pattern for all V2 service code:</strong></p>
 * <ul>
 *   <li>Constructor injection via {@code @RequiredArgsConstructor}</li>
 *   <li>{@code @Transactional} on mutations only</li>
 *   <li>Returns DTOs/view models — controllers never see raw entities</li>
 *   <li>Business validation lives here, not in controllers</li>
 *   <li>Aggregate metrics derived from repositories (no per-student data exposed)</li>
 * </ul>
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CourseAdminService {

    private final CourseRepository courseRepository;
    private final CourseEnrollmentRepository enrollmentRepository;
    private final CourseRatingRepository ratingRepository;
    private final CourseSectionRepository sectionRepository;
    private final CourseLessonRepository lessonRepository;

    private static final Pattern NON_LATIN = Pattern.compile("[^\\w-]");
    private static final Pattern WHITESPACE = Pattern.compile("[\\s]+");

    // ── Queries ──────────────────────────────────────────────────────────

    /**
     * List all courses with aggregate metrics for the admin list view.
     * Ordered by creation date (newest first).
     */
    public List<AdminCourseListItem> listCoursesForAdmin() {
        return courseRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(this::toListItem)
                .toList();
    }

    /**
     * Load a single course with full detail and aggregate metrics.
     *
     * @throws ResourceNotFoundException if course not found
     */
    public AdminCourseDetailView getCourseDetail(Long courseId) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResourceNotFoundException("Course not found"));

        long enrollmentCount = enrollmentRepository.countByCourseId(courseId);
        double avgRating = ratingRepository.averageRatingByCourseId(courseId);
        long ratingCount = ratingRepository.countByCourseId(courseId);

        List<Long> sectionIds = sectionRepository.findByCourseIdOrderBySortOrderAsc(courseId)
                .stream().map(s -> s.getId()).toList();
        long sectionCount = sectionIds.size();
        long lessonCount = sectionIds.stream()
                .mapToLong(sid -> lessonRepository.findByCourseSectionIdOrderBySortOrderAsc(sid).size())
                .sum();

        return AdminCourseDetailView.builder()
                .id(course.getId())
                .title(course.getTitle())
                .slug(course.getSlug())
                .shortDescription(course.getShortDescription())
                .description(course.getDescription())
                .publishStatus(course.getPublishStatus())
                .enrollmentCount(enrollmentCount)
                .avgRating(avgRating)
                .ratingCount(ratingCount)
                .sectionCount(sectionCount)
                .lessonCount(lessonCount)
                .createdAt(course.getCreatedAt())
                .updatedAt(course.getUpdatedAt())
                .build();
    }

    /**
     * Load a course's current data into a form for editing.
     */
    public CourseForm getCourseFormForEdit(Long courseId) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResourceNotFoundException("Course not found"));

        return CourseForm.builder()
                .title(course.getTitle())
                .shortDescription(course.getShortDescription())
                .description(course.getDescription())
                .publishStatus(course.getPublishStatus())
                .build();
    }

    // ── Mutations ────────────────────────────────────────────────────────

    /**
     * Create a new course shell from the admin form.
     *
     * @param adminUserId the admin user creating the course
     * @param form        validated form data
     * @return the created course entity
     */
    @Transactional
    public Course createCourse(Long adminUserId, CourseForm form) {
        String slug = generateUniqueSlug(form.getTitle());

        Course course = Course.builder()
                .createdByUserId(adminUserId)
                .title(form.getTitle().trim())
                .slug(slug)
                .shortDescription(form.getShortDescription())
                .description(form.getDescription())
                .publishStatus(form.getPublishStatus() != null
                        ? form.getPublishStatus()
                        : com.nimvara.courses.model.CoursePublishStatus.DRAFT)
                .build();

        Course saved = courseRepository.save(course);
        log.info("[CourseAdmin] Created course '{}' (id={}, slug={})", saved.getTitle(), saved.getId(), saved.getSlug());
        return saved;
    }

    /**
     * Update an existing course shell.
     *
     * @param courseId the course to update
     * @param form    validated form data
     * @return the updated course entity
     */
    @Transactional
    public Course updateCourse(Long courseId, CourseForm form) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResourceNotFoundException("Course not found"));

        course.setTitle(form.getTitle().trim());
        course.setShortDescription(form.getShortDescription());
        course.setDescription(form.getDescription());

        if (form.getPublishStatus() != null) {
            course.setPublishStatus(form.getPublishStatus());
        }

        // Regenerate slug if title changed
        if (!course.getSlug().equals(toSlug(form.getTitle()))) {
            course.setSlug(generateUniqueSlug(form.getTitle()));
        }

        Course saved = courseRepository.save(course);
        log.info("[CourseAdmin] Updated course '{}' (id={})", saved.getTitle(), saved.getId());
        return saved;
    }

    // ── Private helpers ──────────────────────────────────────────────────

    private AdminCourseListItem toListItem(Course course) {
        long enrollmentCount = enrollmentRepository.countByCourseId(course.getId());
        double avgRating = ratingRepository.averageRatingByCourseId(course.getId());
        long ratingCount = ratingRepository.countByCourseId(course.getId());

        return AdminCourseListItem.builder()
                .id(course.getId())
                .title(course.getTitle())
                .publishStatus(course.getPublishStatus())
                .enrollmentCount(enrollmentCount)
                .avgRating(avgRating)
                .ratingCount(ratingCount)
                .createdAt(course.getCreatedAt())
                .build();
    }

    /**
     * Generate a URL-safe slug from a title, appending a suffix if needed
     * to guarantee uniqueness.
     */
    private String generateUniqueSlug(String title) {
        String base = toSlug(title);
        String candidate = base;
        int suffix = 1;

        while (courseRepository.findBySlug(candidate).isPresent()) {
            candidate = base + "-" + suffix;
            suffix++;
        }
        return candidate;
    }

    static String toSlug(String input) {
        if (input == null || input.isBlank()) return "untitled";
        String normalized = Normalizer.normalize(input.trim(), Normalizer.Form.NFD);
        String slug = WHITESPACE.matcher(normalized).replaceAll("-");
        slug = NON_LATIN.matcher(slug).replaceAll("");
        return slug.toLowerCase(Locale.ENGLISH).replaceAll("-{2,}", "-").replaceAll("^-|-$", "");
    }
}
