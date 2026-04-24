package com.nimvara.focus.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "session_events",
        indexes = {
                @Index(name = "idx_session_events_focus_session_id", columnList = "focus_session_id"),
                @Index(name = "idx_session_events_event_type", columnList = "event_type")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SessionEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "focus_session_id", nullable = false)
    private Long focusSessionId;

    @Column(name = "screenshot_id")
    private Long screenshotId;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false)
    private SessionEventType eventType;

    @Column(name = "occurred_at_second")
    private Integer occurredAtSecond;

    @Column(name = "time_label", length = 50)
    private String timeLabel;

    @Column(length = 255)
    private String reason;

    @Column(name = "engagement_score", precision = 5, scale = 2)
    private BigDecimal engagementScore;

    @Enumerated(EnumType.STRING)
    @Column(name = "engagement_state")
    private EngagementState engagementState;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
