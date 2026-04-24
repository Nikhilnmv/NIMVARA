package com.nimvara.analytics.service;

import com.nimvara.analytics.dto.AdminAnalyticsSummaryView;
import com.nimvara.analytics.dto.AdminCourseAnalyticsView;
import com.nimvara.courses.model.Course;
import com.nimvara.courses.model.CourseContentItem;
import com.nimvara.courses.model.CourseContentType;
import com.nimvara.courses.model.CourseLesson;
import com.nimvara.courses.model.CoursePublishStatus;
import com.nimvara.courses.repository.CourseAssignmentRepository;
import com.nimvara.courses.repository.CourseContentItemRepository;
import com.nimvara.courses.repository.CourseEnrollmentRepository;
import com.nimvara.courses.repository.CourseLessonRepository;
import com.nimvara.courses.repository.CourseRatingRepository;
import com.nimvara.courses.repository.CourseRepository;
import com.nimvara.courses.repository.CourseSectionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;

/**
 * Query-only service for admin-facing aggregate analytics.
 */
@Service
@RequiredArgsConstructor
public class AdminAnalyticsService {

    private final CourseRepository courseRepository;
    private final CourseEnrollmentRepository courseEnrollmentRepository;
    private final CourseRatingRepository courseRatingRepository;
    private final CourseSectionRepository courseSectionRepository;
    private final CourseLessonRepository courseLessonRepository;
    private final CourseContentItemRepository courseContentItemRepository;
    private final CourseAssignmentRepository courseAssignmentRepository;

    public List<AdminCourseAnalyticsView> getCourseAnalytics() {
        return courseRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(this::toCourseAnalytics)
                .sorted(Comparator.comparing(AdminCourseAnalyticsView::getUpdatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();
    }

    public AdminAnalyticsSummaryView getSummary() {
        return buildSummary(getCourseAnalytics());
    }

    public AdminAnalyticsSummaryView buildSummary(List<AdminCourseAnalyticsView> courseAnalytics) {
        long totalRatings = courseAnalytics.stream()
                .mapToLong(AdminCourseAnalyticsView::getRatingCount)
                .sum();
        double weightedRatingSum = courseAnalytics.stream()
                .mapToDouble(course -> course.getAvgRating() * course.getRatingCount())
                .sum();

        return AdminAnalyticsSummaryView.builder()
                .totalCourses(courseAnalytics.size())
                .publishedCourses(countByStatus(courseAnalytics, CoursePublishStatus.PUBLISHED))
                .draftCourses(countByStatus(courseAnalytics, CoursePublishStatus.DRAFT))
                .archivedCourses(countByStatus(courseAnalytics, CoursePublishStatus.ARCHIVED))
                .totalEnrollments(courseAnalytics.stream().mapToLong(AdminCourseAnalyticsView::getEnrollmentCount).sum())
                .totalRatings(totalRatings)
                .averageRating(totalRatings == 0 ? 0.0 : weightedRatingSum / totalRatings)
                .totalSections(courseAnalytics.stream().mapToLong(AdminCourseAnalyticsView::getSectionCount).sum())
                .totalLessons(courseAnalytics.stream().mapToLong(AdminCourseAnalyticsView::getLessonCount).sum())
                .totalContentItems(courseAnalytics.stream().mapToLong(AdminCourseAnalyticsView::getContentItemCount).sum())
                .totalAssignments(courseAnalytics.stream().mapToLong(AdminCourseAnalyticsView::getAssignmentCount).sum())
                .build();
    }

    private long countByStatus(List<AdminCourseAnalyticsView> courseAnalytics, CoursePublishStatus status) {
        return courseAnalytics.stream()
                .filter(course -> course.getPublishStatus() == status)
                .count();
    }

    private AdminCourseAnalyticsView toCourseAnalytics(Course course) {
        long sectionCount = 0;
        long lessonCount = 0;
        long videoCount = 0;
        long fileCount = 0;
        long linkCount = 0;
        long textCount = 0;

        List<Long> sectionIds = courseSectionRepository.findByCourseIdOrderBySortOrderAsc(course.getId()).stream()
                .map(section -> section.getId())
                .toList();
        sectionCount = sectionIds.size();

        for (Long sectionId : sectionIds) {
            List<CourseLesson> lessons = courseLessonRepository.findByCourseSectionIdOrderBySortOrderAsc(sectionId);
            lessonCount += lessons.size();

            for (CourseLesson lesson : lessons) {
                List<CourseContentItem> contentItems = courseContentItemRepository
                        .findByCourseLessonIdOrderBySortOrderAsc(lesson.getId());

                for (CourseContentItem contentItem : contentItems) {
                    if (contentItem.getContentType() == CourseContentType.VIDEO) {
                        videoCount++;
                    } else if (contentItem.getContentType() == CourseContentType.FILE) {
                        fileCount++;
                    } else if (contentItem.getContentType() == CourseContentType.LINK) {
                        linkCount++;
                    } else if (contentItem.getContentType() == CourseContentType.TEXT) {
                        textCount++;
                    }
                }
            }
        }

        return AdminCourseAnalyticsView.builder()
                .courseId(course.getId())
                .title(course.getTitle())
                .publishStatus(course.getPublishStatus())
                .enrollmentCount(courseEnrollmentRepository.countByCourseId(course.getId()))
                .avgRating(courseRatingRepository.averageRatingByCourseId(course.getId()))
                .ratingCount(courseRatingRepository.countByCourseId(course.getId()))
                .sectionCount(sectionCount)
                .lessonCount(lessonCount)
                .contentItemCount(videoCount + fileCount + linkCount + textCount)
                .videoCount(videoCount)
                .fileCount(fileCount)
                .linkCount(linkCount)
                .textCount(textCount)
                .assignmentCount(courseAssignmentRepository.countByCourseId(course.getId()))
                .createdAt(course.getCreatedAt())
                .updatedAt(course.getUpdatedAt())
                .build();
    }
}
