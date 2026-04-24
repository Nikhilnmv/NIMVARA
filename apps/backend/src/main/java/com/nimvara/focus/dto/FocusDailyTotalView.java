package com.nimvara.focus.dto;

import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;

@Data
@Builder
public class FocusDailyTotalView {
    private LocalDate date;
    private String label;
    private Integer totalMinutes;
}
