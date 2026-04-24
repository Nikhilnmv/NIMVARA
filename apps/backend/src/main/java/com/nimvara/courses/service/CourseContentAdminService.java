package com.nimvara.courses.service;

import com.nimvara.common.exception.ResourceNotFoundException;
import com.nimvara.courses.dto.admin.content.*;
import com.nimvara.courses.model.*;
import com.nimvara.courses.repository.*;
import com.nimvara.storage.FileSystemStorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Service handling internal course content modeling (Sections, Lessons, Assignments, Materials).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class CourseContentAdminService {

    private final CourseRepository courseRepository;
    private final CourseSectionRepository sectionRepository;
    private final CourseLessonRepository lessonRepository;
    private final CourseContentItemRepository contentItemRepository;
    private final CourseAssignmentRepository assignmentRepository;
    private final FileSystemStorageService storageService;

    // ── Queries ──────────────────────────────────────────────────────────

    /**
     * Builds the comprehensive read-only curriculum tree for the admin detail page.
     */
    public ContentTreeViewModel getCourseContentTree(Long courseId) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResourceNotFoundException("Course not found"));

        List<CourseSection> sections = sectionRepository.findByCourseIdOrderBySortOrderAsc(courseId);

        List<ContentTreeViewModel.SectionView> sectionViews = sections.stream().map(section -> {
            List<CourseLesson> lessons = lessonRepository.findByCourseSectionIdOrderBySortOrderAsc(section.getId());
            
            List<ContentTreeViewModel.LessonView> lessonViews = lessons.stream().map(lesson -> {
                List<CourseContentItem> items = contentItemRepository.findByCourseLessonIdOrderBySortOrderAsc(lesson.getId());
                List<CourseAssignment> assignments = assignmentRepository.findByCourseLessonId(lesson.getId());

                List<ContentTreeViewModel.ItemView> itemViews = items.stream()
                        .map(item -> ContentTreeViewModel.ItemView.builder()
                                .id(item.getId())
                                .title(item.getTitle())
                                .type(item.getContentType())
                                .url(item.getStoragePath()) 
                                .originalFileName(item.getOriginalFileName())
                                .build())
                        .toList();

                List<ContentTreeViewModel.AssignmentView> assignmentViews = assignments.stream()
                        .map(assn -> ContentTreeViewModel.AssignmentView.builder()
                                .id(assn.getId())
                                .title(assn.getTitle())
                                .maxPoints(assn.getMaxPoints())
                                .build())
                        .toList();

                return ContentTreeViewModel.LessonView.builder()
                        .id(lesson.getId())
                        .title(lesson.getTitle())
                        .description(lesson.getDescription())
                        .estimatedMinutes(lesson.getEstimatedMinutes())
                        .sortOrder(lesson.getSortOrder())
                        .items(itemViews)
                        .assignments(assignmentViews)
                        .build();
            }).toList();

            return ContentTreeViewModel.SectionView.builder()
                    .id(section.getId())
                    .title(section.getTitle())
                    .description(section.getDescription())
                    .sortOrder(section.getSortOrder())
                    .lessons(lessonViews)
                    .build();
        }).toList();

        return ContentTreeViewModel.builder()
                .courseId(course.getId())
                .courseTitle(course.getTitle())
                .sections(sectionViews)
                .build();
    }

    // ── Mutations ────────────────────────────────────────────────────────

    @Transactional
    public void createSection(Long courseId, SectionForm form) {
        Course course = courseRepository.findById(courseId)
                .orElseThrow(() -> new ResourceNotFoundException("Course not found"));

        int sortOrder = form.getSortOrder() != null ? form.getSortOrder() : getNextSectionOrder(courseId);

        CourseSection section = CourseSection.builder()
                .courseId(course.getId())
                .title(form.getTitle())
                .description(form.getDescription())
                .sortOrder(sortOrder)
                .build();

        sectionRepository.save(section);
        log.info("[CourseContent] Added section '{}' to course {}", section.getTitle(), courseId);
    }

    @Transactional
    public void createLesson(Long courseId, Long sectionId, LessonForm form) {
        CourseSection section = sectionRepository.findById(sectionId)
                .orElseThrow(() -> new ResourceNotFoundException("Section not found"));

        // Ensure section belongs to course
        if (!section.getCourseId().equals(courseId)) {
            throw new IllegalArgumentException("Section does not belong to course");
        }

        int sortOrder = getNextLessonOrder(sectionId);

        CourseLesson lesson = CourseLesson.builder()
                .courseSectionId(section.getId())
                .title(form.getTitle())
                .description(form.getDescription())
                .estimatedMinutes(form.getEstimatedMinutes())
                .sortOrder(sortOrder)
                .build();

        lessonRepository.save(lesson);
        log.info("[CourseContent] Added lesson '{}' to section {}", lesson.getTitle(), sectionId);
    }

    @Transactional
    public void addMaterial(Long courseId, Long lessonId, MaterialUploadForm form) {
        CourseLesson lesson = lessonRepository.findById(lessonId)
                .orElseThrow(() -> new ResourceNotFoundException("Lesson not found"));

        // Validate course matches loosely by looking up section
        CourseSection section = sectionRepository.findById(lesson.getCourseSectionId()).orElseThrow();
        if (!section.getCourseId().equals(courseId)) {
            throw new IllegalArgumentException("Lesson does not belong to course");
        }

        String subDir = "courses/" + courseId + "/materials";
        String relativePath = storageService.store(form.getFile(), subDir);

        int sortOrder = getNextItemOrder(lessonId);
        
        // Determine type simply
        CourseContentType type = CourseContentType.FILE;
        String mimeType = form.getFile().getContentType();
        if (mimeType != null && mimeType.startsWith("video/")) {
            type = CourseContentType.VIDEO;
        }

        CourseContentItem item = CourseContentItem.builder()
                .courseLessonId(lesson.getId())
                .contentType(type)
                .title(form.getTitle())
                .description(form.getDescription())
                .originalFileName(form.getFile().getOriginalFilename())
                .storagePath(relativePath)
                .mimeType(mimeType)
                .fileSizeBytes(form.getFile().getSize())
                .sortOrder(sortOrder)
                .build();

        contentItemRepository.save(item);
        log.info("[CourseContent] Added material '{}' to lesson {}", item.getTitle(), lessonId);
    }

    @Transactional
    public void createAssignment(Long courseId, Long lessonId, AssignmentForm form) {
        if (!courseRepository.existsById(courseId)) {
            throw new ResourceNotFoundException("Course not found");
        }

        if (lessonId != null) {
            CourseLesson lesson = lessonRepository.findById(lessonId)
                    .orElseThrow(() -> new ResourceNotFoundException("Lesson not found"));
            CourseSection section = sectionRepository.findById(lesson.getCourseSectionId()).orElseThrow();
            if (!section.getCourseId().equals(courseId)) {
                throw new IllegalArgumentException("Lesson does not belong to course");
            }
        }

        CourseAssignment assignment = CourseAssignment.builder()
                .courseId(courseId)
                .courseLessonId(lessonId)
                .title(form.getTitle())
                .instructions(form.getInstructions())
                .maxPoints(form.getMaxPoints() != null ? form.getMaxPoints() : 100)
                .build();

        assignmentRepository.save(assignment);
        log.info("[CourseContent] Added assignment '{}' to course {}", assignment.getTitle(), courseId);
    }

    // ── Helpers ──────────────────────────────────────────────────────────

    private int getNextSectionOrder(Long courseId) {
        return sectionRepository.findByCourseIdOrderBySortOrderAsc(courseId)
                .stream()
                .mapToInt(CourseSection::getSortOrder)
                .max()
                .orElse(0) + 1;
    }

    private int getNextLessonOrder(Long sectionId) {
        return lessonRepository.findByCourseSectionIdOrderBySortOrderAsc(sectionId)
                .stream()
                .mapToInt(CourseLesson::getSortOrder)
                .max()
                .orElse(0) + 1;
    }

    private int getNextItemOrder(Long lessonId) {
        return contentItemRepository.findByCourseLessonIdOrderBySortOrderAsc(lessonId)
                .stream()
                .mapToInt(CourseContentItem::getSortOrder)
                .max()
                .orElse(0) + 1;
    }
}
