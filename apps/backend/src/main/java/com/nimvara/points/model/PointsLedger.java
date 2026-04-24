package com.nimvara.points.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "points_ledger",
        indexes = {
                @Index(name = "idx_points_ledger_user_id", columnList = "user_id"),
                @Index(name = "idx_points_ledger_user_created_at", columnList = "user_id, created_at"),
                @Index(name = "idx_points_ledger_source", columnList = "source_type, source_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PointsLedger {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "delta_points", nullable = false)
    private Integer deltaPoints;

    @Enumerated(EnumType.STRING)
    @Column(name = "entry_type", nullable = false)
    private PointsEntryType entryType;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false)
    private PointsSourceType sourceType;

    @Column(name = "source_id")
    private Long sourceId;

    @Column(length = 500)
    private String description;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
