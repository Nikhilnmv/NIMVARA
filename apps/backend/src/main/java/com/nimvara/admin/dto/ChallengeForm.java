package com.nimvara.admin.dto;

import com.nimvara.challenges.model.ChallengeType;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDateTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChallengeForm {

    @NotBlank
    private String title;

    private String description;

    @NotNull
    private ChallengeType challengeType;

    @NotNull
    @Min(1)
    private Integer targetValue;

    @NotNull
    @Min(1)
    private Integer pointsReward;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime startsAt;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME)
    private LocalDateTime endsAt;

    @Builder.Default
    private Boolean active = true;

    @Builder.Default
    private Boolean repeatable = false;

    @Builder.Default
    @Min(1)
    private Integer windowDays = 1;

    @Min(1)
    private Integer targetSessions;

    @Min(1)
    private Integer targetMinutes;

    @Min(1)
    private Integer minSessionMinutes;

    @Min(1)
    private Integer requiredCount;

    @Min(1)
    private Integer targetDays;

    @Min(1)
    private Integer minMinutesPerDay;

    @Min(0)
    private Integer minAverageEngagement;

    @Min(1)
    private Integer minSessions;
}
