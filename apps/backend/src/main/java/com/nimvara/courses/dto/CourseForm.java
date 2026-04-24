package com.nimvara.courses.dto;

import com.nimvara.courses.model.CoursePublishStatus;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Form object for creating or updating a course shell.
 * Binds to the admin course create/edit forms.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CourseForm {

    @NotBlank(message = "Title is required")
    @Size(min = 2, max = 200, message = "Title must be between 2 and 200 characters")
    private String title;

    @Size(max = 500, message = "Short description must not exceed 500 characters")
    private String shortDescription;

    @Size(max = 5000, message = "Description must not exceed 5000 characters")
    private String description;

    @Builder.Default
    private CoursePublishStatus publishStatus = CoursePublishStatus.DRAFT;
}
