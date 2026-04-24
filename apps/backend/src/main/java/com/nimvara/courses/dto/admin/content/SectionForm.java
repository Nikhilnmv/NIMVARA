package com.nimvara.courses.dto.admin.content;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SectionForm {
    @NotBlank(message = "Title is required")
    private String title;
    
    private String description;
    
    // Default to end of list
    private Integer sortOrder;
}
