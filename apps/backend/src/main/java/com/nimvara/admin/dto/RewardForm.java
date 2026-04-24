package com.nimvara.admin.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RewardForm {

    @NotBlank(message = "Name is required")
    private String name;

    private String description;

    @NotNull(message = "Points cost is required")
    @Min(value = 1, message = "Points cost must be at least 1")
    private Integer pointsCost;

    @Builder.Default
    private Boolean active = true;

    private org.springframework.web.multipart.MultipartFile imageFile;
    private String rewardCode;
}
