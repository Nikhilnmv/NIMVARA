package com.nimvara.courses.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "course_lesson_progress",
        indexes = {
                @Index(name = "idx_course_lesson_progress_enrollment_id", columnList = "course_enrollment_id"),
                @Index(name = "idx_course_lesson_progress_lesson_id", columnList = "course_lesson_id")
        },
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_course_lesson_progress_enrollment_lesson", columnNames = {"course_enrollment_id", "course_lesson_id"})
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CourseLessonProgress {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "course_enrollment_id", nullable = false)
    private Long courseEnrollmentId;

    @Column(name = "course_lesson_id", nullable = false)
    private Long courseLessonId;

    @Column(nullable = false)
    @Builder.Default
    private Boolean completed = false;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "last_viewed_at")
    private LocalDateTime lastViewedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
