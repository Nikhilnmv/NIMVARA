package com.nimvara.courses.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "course_assignment_submissions",
        indexes = {
                @Index(name = "idx_course_assignment_submissions_assignment_id", columnList = "course_assignment_id"),
                @Index(name = "idx_course_assignment_submissions_enrollment_id", columnList = "course_enrollment_id"),
                @Index(name = "idx_course_assignment_submissions_status", columnList = "status")
        },
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_course_assignment_submissions_assignment_enrollment", columnNames = {"course_assignment_id", "course_enrollment_id"})
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CourseAssignmentSubmission {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "course_assignment_id", nullable = false)
    private Long courseAssignmentId;

    @Column(name = "course_enrollment_id", nullable = false)
    private Long courseEnrollmentId;

    @Column(name = "submission_text", columnDefinition = "TEXT")
    private String submissionText;

    @Column(name = "submission_path", length = 500)
    private String submissionPath;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private CourseAssignmentSubmissionStatus status = CourseAssignmentSubmissionStatus.NOT_SUBMITTED;

    @Column(name = "submitted_at")
    private LocalDateTime submittedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
