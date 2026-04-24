package com.nimvara.courses.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "course_content_items",
        indexes = {
                @Index(name = "idx_course_content_items_lesson_id", columnList = "course_lesson_id"),
                @Index(name = "idx_course_content_items_content_type", columnList = "content_type")
        },
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_course_content_items_lesson_sort", columnNames = {"course_lesson_id", "sort_order"})
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CourseContentItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "course_lesson_id", nullable = false)
    private Long courseLessonId;

    @Enumerated(EnumType.STRING)
    @Column(name = "content_type", nullable = false)
    private CourseContentType contentType;

    @Column(nullable = false)
    private String title;

    @Column(length = 500)
    private String description;

    @Column(name = "content_text", columnDefinition = "TEXT")
    private String contentText;

    @Column(name = "external_url", length = 500)
    private String externalUrl;

    @Column(name = "storage_path", length = 500)
    private String storagePath;

    @Column(name = "original_file_name")
    private String originalFileName;

    @Column(name = "mime_type", length = 100)
    private String mimeType;

    @Column(name = "file_size_bytes")
    private Long fileSizeBytes;

    @Column(name = "duration_seconds")
    private Integer durationSeconds;

    @Column(name = "sort_order", nullable = false)
    @Builder.Default
    private Integer sortOrder = 0;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
