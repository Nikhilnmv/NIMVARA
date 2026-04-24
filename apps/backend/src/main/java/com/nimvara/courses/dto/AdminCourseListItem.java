package com.nimvara.courses.dto;

import com.nimvara.courses.model.CoursePublishStatus;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * Read-only view model for the admin course list page.
 * Exposes only aggregate metrics — no student-level data.
 */
@Data
@Builder
public class AdminCourseListItem {

    private Long id;
    private String title;
    private CoursePublishStatus publishStatus;
    private long enrollmentCount;
    private double avgRating;
    private long ratingCount;
    private LocalDateTime createdAt;
}
