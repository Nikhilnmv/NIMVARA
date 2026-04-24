package com.nimvara.courses.dto.student;

import com.nimvara.courses.dto.admin.content.ContentTreeViewModel;
import lombok.Builder;
import lombok.Data;

import java.util.Map;

/**
 * Student-facing course detail view model.
 * Includes enrollment state, personal progress, and content tree.
 * Never exposes admin-only or other-student metrics.
 */
@Data
@Builder
public class StudentCourseDetailView {

    private Long id;
    private String title;
    private String slug;
    private String shortDescription;
    private String description;

    // Aggregate public metrics
    private double avgRating;
    private long ratingCount;
    private long enrollmentCount;

    // Enrollment state for the current student
    private boolean enrolled;
    private Long enrollmentId;

    // Personal progress (Day 7)
    private double progressPercent;
    private Map<Long, Boolean> lessonProgressMap;
    private Map<Long, String> assignmentStatusMap;

    // Curriculum tree (only populated if enrolled)
    private ContentTreeViewModel contentTree;
}
