package com.nimvara.focus.dto;

import com.nimvara.focus.model.FocusContextType;
import com.nimvara.focus.model.FocusSessionStatus;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
public class FocusHistoryEntryView {
    private Long sessionId;
    private FocusContextType contextType;
    private FocusSessionStatus status;
    private String targetTitle;
    private String targetPath;
    private LocalDateTime startedAt;
    private LocalDateTime endedAt;
    private Integer totalDurationMinutes;
    private Integer focusDurationMinutes;
    private Integer distractionDurationMinutes;
    private Integer fatigueDurationMinutes;
    private BigDecimal averageEngagement;
    private Integer pointsAwarded;
    private String finalizationError;
    private String summaryText;
    private String reportSource;
}
