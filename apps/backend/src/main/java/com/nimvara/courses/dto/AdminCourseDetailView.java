package com.nimvara.courses.dto;

import com.nimvara.courses.model.CoursePublishStatus;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * Detailed read-only view model for the admin course detail/summary page.
 * Includes aggregate metrics but never exposes per-student progress.
 */
@Data
@Builder
public class AdminCourseDetailView {

    private Long id;
    private String title;
    private String slug;
    private String shortDescription;
    private String description;
    private CoursePublishStatus publishStatus;

    // Aggregate metrics
    private long enrollmentCount;
    private double avgRating;
    private long ratingCount;
    private long sectionCount;
    private long lessonCount;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
