package com.nimvara.courses.dto.admin.content;

import com.nimvara.courses.model.CourseContentType;
import lombok.Builder;

import java.util.List;

/**
 * A hierarchical view of a course's curriculum for the admin dashboard.
 */
@Builder
public record ContentTreeViewModel(
        Long courseId,
        String courseTitle,
        List<SectionView> sections
) {

    @Builder
    public record SectionView(
            Long id,
            String title,
            String description,
            Integer sortOrder,
            List<LessonView> lessons
    ) {}

    @Builder
    public record LessonView(
            Long id,
            String title,
            String description,
            Integer estimatedMinutes,
            Integer sortOrder,
            List<ItemView> items,
            List<AssignmentView> assignments
    ) {}

    @Builder
    public record ItemView(
            Long id,
            String title,
            CourseContentType type,
            String url,
            String originalFileName
    ) {
        public boolean isFile() {
            return type == CourseContentType.FILE || type == CourseContentType.VIDEO;
        }
    }

    @Builder
    public record AssignmentView(
            Long id,
            String title,
            Integer maxPoints
    ) {}
}
