package com.nimvara.workspace.repository;

import com.nimvara.workspace.model.WorkspaceNote;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repository for {@link WorkspaceNote} persistence operations.
 */
@Repository
public interface WorkspaceNoteRepository extends JpaRepository<WorkspaceNote, Long> {

    List<WorkspaceNote> findByWorkspaceModuleIdOrderByUpdatedAtDesc(Long workspaceModuleId);
    void deleteByWorkspaceModuleId(Long workspaceModuleId);
}
