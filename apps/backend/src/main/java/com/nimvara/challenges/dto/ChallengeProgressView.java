package com.nimvara.challenges.dto;

import com.nimvara.challenges.model.ChallengeType;
import lombok.Builder;
import lombok.Value;

@Value
@Builder
public class ChallengeProgressView {
    Long challengeId;
    String title;
    String description;
    ChallengeType type;
    int currentProgress;
    int targetValue;
    int pointsReward;
    boolean completed;
    int progressPercent;
    boolean repeatable;
}
