package com.nimvara.focus.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * Backend-owned focus session record.
 * Flat foreign key IDs are used deliberately to keep the monolith persistence
 * layer easy to evolve without deep JPA graph coupling.
 */
@Entity
@Table(
        name = "focus_sessions",
        indexes = {
                @Index(name = "idx_focus_sessions_user_started_at", columnList = "user_id, started_at"),
                @Index(name = "idx_focus_sessions_workspace_module_id", columnList = "workspace_module_id"),
                @Index(name = "idx_focus_sessions_course_enrollment_id", columnList = "course_enrollment_id"),
                @Index(name = "idx_focus_sessions_status", columnList = "status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FocusSession {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "ai_session_id")
    private String aiSessionId;

    @Enumerated(EnumType.STRING)
    @Column(name = "context_type", nullable = false)
    @Builder.Default
    private FocusContextType contextType = FocusContextType.STANDALONE;

    @Column(name = "workspace_module_id")
    private Long workspaceModuleId;

    @Column(name = "course_enrollment_id")
    private Long courseEnrollmentId;

    @Column(name = "course_lesson_id")
    private Long courseLessonId;

    @Column(name = "started_at", nullable = false)
    private LocalDateTime startedAt;

    @Column(name = "ended_at")
    private LocalDateTime endedAt;

    @Column(name = "duration_seconds")
    private Integer durationSeconds;

    @Column(name = "finalization_error", columnDefinition = "TEXT")
    private String finalizationError;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    @Builder.Default
    private FocusSessionStatus status = FocusSessionStatus.ACTIVE;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false)
    @Builder.Default
    private FocusSessionSource source = FocusSessionSource.MANUAL;

    @Enumerated(EnumType.STRING)
    @Column(name = "last_engagement_state", nullable = false)
    @Builder.Default
    private EngagementState lastEngagementState = EngagementState.FOCUSED;

    @Column(name = "points_awarded", nullable = false)
    @Builder.Default
    private Integer pointsAwarded = 0;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public boolean isActive() {
        return endedAt == null && (status == FocusSessionStatus.ACTIVE || status == FocusSessionStatus.STOP_FAILED);
    }

    public Long getBoardId() {
        return workspaceModuleId;
    }

    public void setBoardId(Long boardId) {
        this.workspaceModuleId = boardId;
        this.contextType = FocusContextType.WORKSPACE;
        this.courseEnrollmentId = null;
        this.courseLessonId = null;
    }

    public Integer getDurationMinutes() {
        if (durationSeconds == null) {
            return null;
        }
        return Math.max(0, durationSeconds / 60);
    }

    public void setDurationMinutes(Integer durationMinutes) {
        this.durationSeconds = durationMinutes == null ? null : durationMinutes * 60;
    }

    public EngagementState getEngagementState() {
        return lastEngagementState;
    }

    public void setEngagementState(EngagementState engagementState) {
        this.lastEngagementState = engagementState;
    }
}
