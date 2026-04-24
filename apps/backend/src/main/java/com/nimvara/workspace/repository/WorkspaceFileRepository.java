package com.nimvara.workspace.repository;

import com.nimvara.workspace.model.WorkspaceFile;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface WorkspaceFileRepository extends JpaRepository<WorkspaceFile, Long> {

    List<WorkspaceFile> findByWorkspaceModuleIdOrderByCreatedAtDesc(Long workspaceModuleId);
}
