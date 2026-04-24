package com.nimvara.courses.dto.admin.content;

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
public class AssignmentForm {
    @NotBlank(message = "Title is required")
    private String title;
    
    private String instructions;
    
    @NotNull(message = "Max points required")
    @Builder.Default
    private Integer maxPoints = 100;
}
