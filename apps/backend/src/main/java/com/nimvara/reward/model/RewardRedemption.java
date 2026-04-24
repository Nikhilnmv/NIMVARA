package com.nimvara.reward.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * Records a student's redemption of a reward using their earned points.
 * Uses flat userId and rewardId references (no JPA relationships for MVP).
 */
@Entity
@Table(
        name = "reward_redemptions",
        indexes = {
                @Index(name = "idx_reward_redemptions_user_id", columnList = "user_id"),
                @Index(name = "idx_reward_redemptions_redeemed_at", columnList = "redeemed_at")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RewardRedemption {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "reward_id", nullable = false)
    private Long rewardId;

    @Column(name = "points_ledger_id")
    private Long pointsLedgerId;

    @CreationTimestamp
    @Column(name = "redeemed_at", nullable = false, updatable = false)
    private LocalDateTime redeemedAt;

    @Column(nullable = false)
    @Enumerated(EnumType.STRING)
    @Builder.Default
    private RedemptionStatus status = RedemptionStatus.SUCCESS;

    @Column(name = "code", length = 20)
    private String code;

    // Denormalized for query performance
    @Column(name = "points_cost", nullable = false)
    private Integer pointsCost;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
