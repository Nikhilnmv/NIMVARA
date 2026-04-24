package com.nimvara.points.dto;

import com.nimvara.points.model.PointsEntryType;
import lombok.Builder;
import lombok.Value;

import java.time.LocalDateTime;

@Value
@Builder
public class PointsActivityView {
    Long id;
    Integer deltaPoints;
    PointsEntryType entryType;
    String description;
    LocalDateTime createdAt;
}
