package com.nimvara.focus.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(name = "session_reports")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SessionReport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "focus_session_id", nullable = false, unique = true)
    private Long focusSessionId;

    @Column(name = "focus_time_seconds", nullable = false)
    @Builder.Default
    private Integer focusTimeSeconds = 0;

    @Column(name = "distraction_time_seconds", nullable = false)
    @Builder.Default
    private Integer distractionTimeSeconds = 0;

    @Column(name = "fatigue_time_seconds", nullable = false)
    @Builder.Default
    private Integer fatigueTimeSeconds = 0;

    @Column(name = "away_time_seconds", nullable = false)
    @Builder.Default
    private Integer awayTimeSeconds = 0;

    @Column(name = "focus_percentage", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal focusPercentage = BigDecimal.ZERO;

    @Column(name = "distraction_percentage", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal distractionPercentage = BigDecimal.ZERO;

    @Column(name = "fatigue_percentage", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal fatiguePercentage = BigDecimal.ZERO;

    @Column(name = "away_percentage", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal awayPercentage = BigDecimal.ZERO;

    @Column(name = "average_engagement", nullable = false, precision = 5, scale = 2)
    @Builder.Default
    private BigDecimal averageEngagement = BigDecimal.ZERO;

    @Column(name = "peak_engagement", nullable = false)
    @Builder.Default
    private Integer peakEngagement = 0;

    @Column(name = "min_engagement", nullable = false)
    @Builder.Default
    private Integer minEngagement = 0;

    @Column(name = "yawn_count", nullable = false)
    @Builder.Default
    private Integer yawnCount = 0;

    @Column(name = "look_away_count", nullable = false)
    @Builder.Default
    private Integer lookAwayCount = 0;

    @Column(name = "movement_events", nullable = false)
    @Builder.Default
    private Integer movementEvents = 0;

    @Column(name = "state_transitions", nullable = false)
    @Builder.Default
    private Integer stateTransitions = 0;

    @Enumerated(EnumType.STRING)
    @Column(name = "report_source", nullable = false)
    @Builder.Default
    private SessionReportSource reportSource = SessionReportSource.MANUAL;

    @Column(name = "summary_text", columnDefinition = "TEXT")
    private String summaryText;

    @Column(name = "ai_summary_json", columnDefinition = "TEXT")
    private String aiSummaryJson;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}
