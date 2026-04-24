package com.nimvara.workspace.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class BoardCardView {
    private Long id;
    private String title;
    private String description;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private int totalTasks;
    private int completedTasks;
    private int pendingTasks;
    private int noteCount;
    private int fileCount;

    public int getCompletionPercent() {
        if (totalTasks == 0) {
            return 0;
        }
        return (completedTasks * 100) / totalTasks;
    }
}
