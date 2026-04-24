package com.nimvara.analytics.dto;

import com.nimvara.courses.model.CoursePublishStatus;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * Aggregate-only admin projection for a single course.
 */
@Data
@Builder
public class AdminCourseAnalyticsView {

    private Long courseId;
    private String title;
    private CoursePublishStatus publishStatus;

    private long enrollmentCount;
    private double avgRating;
    private long ratingCount;

    private long sectionCount;
    private long lessonCount;
    private long contentItemCount;
    private long videoCount;
    private long fileCount;
    private long linkCount;
    private long textCount;
    private long assignmentCount;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
