package com.nimvara.focus.dto;

import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class FocusScreenshotView {
    private Long screenshotId;
    private String timeLabel;
    private String reason;
    private String imageUrl;
}
