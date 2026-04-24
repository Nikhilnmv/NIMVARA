package com.nimvara.focus.dto;

import com.nimvara.focus.model.EngagementState;
import com.nimvara.focus.model.SessionEventType;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

@Data
@Builder
public class FocusTimelineEventView {
    private Long screenshotId;
    private SessionEventType eventType;
    private String title;
    private String description;
    private String timeLabel;
    private Integer occurredAtSecond;
    private BigDecimal engagementScore;
    private EngagementState engagementState;
}
