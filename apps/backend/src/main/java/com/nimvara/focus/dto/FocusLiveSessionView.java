package com.nimvara.focus.dto;

import com.nimvara.focus.model.EngagementState;
import com.nimvara.focus.model.FocusMonitorMode;
import com.nimvara.focus.model.FocusSessionStatus;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class FocusLiveSessionView {
    private Long sessionId;
    private FocusSessionStatus status;
    private boolean aiConnected;
    private String targetTitle;
    private EngagementState currentState;
    private Integer currentScore;
    private Integer trackedFocusMinutes;
    private Double averageEngagement;
    private String message;
    private FocusMonitorMode monitorMode;
    private boolean monitorVisible;
}
