package com.nimvara.courses.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "courses",
        indexes = {
                @Index(name = "idx_courses_publish_status", columnList = "publish_status"),
                @Index(name = "idx_courses_created_by_user_id", columnList = "created_by_user_id")
        },
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_courses_slug", columnNames = "slug")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Course {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "created_by_user_id", nullable = false)
    private Long createdByUserId;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String slug;

    @Column(name = "short_description", length = 500)
    private String shortDescription;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "thumbnail_path", length = 500)
    private String thumbnailPath;

    @Enumerated(EnumType.STRING)
    @Column(name = "publish_status", nullable = false)
    @Builder.Default
    private CoursePublishStatus publishStatus = CoursePublishStatus.DRAFT;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
