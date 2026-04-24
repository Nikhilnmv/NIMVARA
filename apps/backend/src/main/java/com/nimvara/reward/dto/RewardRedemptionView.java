package com.nimvara.reward.dto;

import com.nimvara.reward.model.RedemptionStatus;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class RewardRedemptionView {
    private Long id;
    private Long rewardId;
    private String rewardName;
    private Integer pointsCost;
    private LocalDateTime redeemedAt;
    private RedemptionStatus status;
    private String code;
}
