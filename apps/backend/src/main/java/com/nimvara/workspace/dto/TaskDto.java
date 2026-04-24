package com.nimvara.workspace.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TaskDto {

    private Long id;

    @NotBlank(message = "Task title is required")
    @Size(min = 1, max = 80, message = "Task title must be between 1 and 80 characters")
    private String title;

    private LocalDate dueDate;

    @Builder.Default
    private Boolean completed = false;
}
