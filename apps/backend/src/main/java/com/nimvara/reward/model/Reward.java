package com.nimvara.reward.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * A reward that students can redeem using their earned points.
 */
@Entity
@Table(
        name = "rewards",
        indexes = {
                @Index(name = "idx_rewards_points_cost", columnList = "points_cost"),
                @Index(name = "idx_rewards_active", columnList = "active")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Reward {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(length = 500)
    private String description;

    @Column(name = "points_cost", nullable = false)
    private Integer pointsCost;

    @Column(nullable = false)
    @Builder.Default
    private Boolean active = true;

    @Column(name = "image_url")
    private String imageUrl;

    @Column(name = "reward_code")
    private String rewardCode;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
