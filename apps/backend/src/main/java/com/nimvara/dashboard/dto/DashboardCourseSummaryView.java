package com.nimvara.dashboard.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class DashboardCourseSummaryView {
    private Long courseId;
    private String title;
    private String shortDescription;
    private Double progressPercent;
    private Integer totalLessons;
    private Integer completedLessons;
    private Integer assignmentCount;
    private Integer submittedAssignmentCount;
    private LocalDateTime lastActivityAt;
    private String path;
}
