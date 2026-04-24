package com.nimvara.dashboard.dto;

import com.nimvara.focus.model.EngagementState;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class RecentSessionView {
    private Long id;
    private Long boardId;
    private String boardTitle;
    private Integer durationMinutes;
    private EngagementState engagementState;
    private Integer pointsAwarded;
    private LocalDateTime endedAt;
}
