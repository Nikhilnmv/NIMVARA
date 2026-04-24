package com.nimvara.courses.dto.student;

import lombok.Builder;
import lombok.Data;

/**
 * Catalog card data for the student course list.
 */
@Data
@Builder
public class StudentCourseListItem {

    private Long id;
    private String title;
    private String shortDescription;
    private double avgRating;
    private long ratingCount;
    private long enrollmentCount;
    private boolean enrolled;
    private double progressPercent;
}
