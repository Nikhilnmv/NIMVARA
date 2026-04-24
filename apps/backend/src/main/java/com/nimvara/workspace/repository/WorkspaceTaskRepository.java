package com.nimvara.workspace.repository;

import com.nimvara.workspace.model.WorkspaceTask;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repository for {@link WorkspaceTask} persistence operations.
 */
@Repository
public interface WorkspaceTaskRepository extends JpaRepository<WorkspaceTask, Long> {

    List<WorkspaceTask> findByWorkspaceModuleIdOrderByDueDateAscIdAsc(Long workspaceModuleId);

    List<WorkspaceTask> findByWorkspaceModuleIdAndCompleted(Long workspaceModuleId, Boolean completed);

    void deleteByWorkspaceModuleId(Long workspaceModuleId);
}
