package com.nimvara.workspace.model;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * Freeform note inside a workspace module.
 */
@Entity
@Table(
        name = "workspace_notes",
        indexes = {
                @Index(name = "idx_workspace_notes_module_id", columnList = "workspace_module_id")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class WorkspaceNote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "workspace_module_id", nullable = false)
    private Long workspaceModuleId;

    @Column(nullable = false)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String content;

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
