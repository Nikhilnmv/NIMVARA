package com.nimvara.focus.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "session_screenshots",
        indexes = {
                @Index(name = "idx_session_screenshots_focus_session_id", columnList = "focus_session_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SessionScreenshot {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "focus_session_id", nullable = false)
    private Long focusSessionId;

    @Column(name = "occurred_at_second")
    private Integer occurredAtSecond;

    @Column(name = "time_label", length = 50)
    private String timeLabel;

    @Column(nullable = false, length = 100)
    private String reason;

    @Column(name = "image_path", nullable = false, length = 500)
    private String imagePath;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
