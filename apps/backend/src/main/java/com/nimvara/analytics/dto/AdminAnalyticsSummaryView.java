package com.nimvara.analytics.dto;

import lombok.Builder;
import lombok.Data;

/**
 * Top-level aggregate metrics for admin overview and analytics screens.
 */
@Data
@Builder
public class AdminAnalyticsSummaryView {

    private long totalCourses;
    private long publishedCourses;
    private long draftCourses;
    private long archivedCourses;

    private long totalEnrollments;
    private long totalRatings;
    private double averageRating;

    private long totalSections;
    private long totalLessons;
    private long totalContentItems;
    private long totalAssignments;
}
