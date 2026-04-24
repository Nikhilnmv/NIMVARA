package com.nimvara.challenges.model;

import com.nimvara.points.model.PointsSourceType;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "challenge_completions",
        uniqueConstraints = {
                @UniqueConstraint(name = "uq_challenge_completions_key", columnNames = {"challenge_id", "user_id", "completion_key"})
        },
        indexes = {
                @Index(name = "idx_challenge_completions_user_id", columnList = "user_id"),
                @Index(name = "idx_challenge_completions_points_ledger_id", columnList = "points_ledger_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChallengeCompletion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "challenge_id", nullable = false)
    private Long challengeId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private ChallengeCompletionStatus status = ChallengeCompletionStatus.COMPLETED;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type")
    private PointsSourceType sourceType;

    @Column(name = "source_id")
    private Long sourceId;

    @Column(name = "points_ledger_id")
    private Long pointsLedgerId;

    @Column(name = "completion_key", nullable = false)
    private String completionKey;

    @Column(name = "completed_at", nullable = false)
    private LocalDateTime completedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    void initializeCompletionTime() {
        if (completedAt == null) {
            completedAt = LocalDateTime.now();
        }
    }
}
