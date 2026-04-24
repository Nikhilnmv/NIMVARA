package com.nimvara.dashboard.dto;

import com.nimvara.workspace.model.TimetableEntryType;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class DashboardTimetableItemView {
    private Long id;
    private String title;
    private String description;
    private TimetableEntryType entryType;
    private LocalDateTime startAt;
    private LocalDateTime endAt;
    private String path;
}
