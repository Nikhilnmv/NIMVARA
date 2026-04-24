package com.nimvara.workspace.repository;

import com.nimvara.workspace.model.WorkspaceModule;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repository for {@link WorkspaceModule} persistence operations.
 */
@Repository
public interface WorkspaceModuleRepository extends JpaRepository<WorkspaceModule, Long> {

    List<WorkspaceModule> findByUserIdOrderByCreatedAtDesc(Long userId);
}
