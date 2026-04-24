package com.nimvara.focus.dto;

import com.nimvara.focus.model.FocusContextType;
import com.nimvara.focus.model.FocusSessionStatus;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
public class FocusReportView {
    private Long sessionId;
    private FocusContextType contextType;
    private FocusSessionStatus status;
    private String targetTitle;
    private String targetSubtitle;
    private String targetPath;
    private LocalDateTime startedAt;
    private LocalDateTime endedAt;
    private Integer totalDurationMinutes;
    private Integer focusDurationMinutes;
    private Integer distractionDurationMinutes;
    private Integer fatigueDurationMinutes;
    private Integer awayDurationMinutes;
    private BigDecimal focusPercentage;
    private BigDecimal distractionPercentage;
    private BigDecimal fatiguePercentage;
    private BigDecimal awayPercentage;
    private BigDecimal averageEngagement;
    private Integer peakEngagement;
    private Integer minEngagement;
    private Integer stateTransitions;
    private Integer pointsAwarded;
    private String finalizationError;
    private String reportSource;
    private String summaryText;
    private List<FocusTimelineEventView> timeline;
    private List<FocusScreenshotView> screenshots;
}
