package com.nimvara.focus.dto;

import com.nimvara.focus.model.FocusContextType;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class FocusTargetView {
    private Long targetId;
    private FocusContextType contextType;
    private String contextLabel;
    private String title;
    private String subtitle;
    private String path;
}
