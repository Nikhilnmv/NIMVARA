package com.nimvara.workspace.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Task inside a workspace module.
 */
@Entity
@Table(
        name = "workspace_tasks",
        indexes = {
                @Index(name = "idx_workspace_tasks_module_id", columnList = "workspace_module_id"),
                @Index(name = "idx_workspace_tasks_due_date", columnList = "due_date"),
                @Index(name = "idx_workspace_tasks_completed", columnList = "completed")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WorkspaceTask {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "workspace_module_id", nullable = false)
    private Long workspaceModuleId;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Column(nullable = false)
    @Builder.Default
    private Boolean completed = false;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    public Long getBoardId() {
        return workspaceModuleId;
    }

    public void setBoardId(Long boardId) {
        this.workspaceModuleId = boardId;
    }
}
