package com.nimvara.workspace;

import com.nimvara.focus.model.EngagementState;
import com.nimvara.focus.model.FocusContextType;
import com.nimvara.focus.model.FocusSession;
import com.nimvara.focus.model.FocusSessionSource;
import com.nimvara.focus.model.FocusSessionStatus;
import com.nimvara.focus.repository.FocusSessionRepository;
import com.nimvara.user.model.Jurisdiction;
import com.nimvara.user.model.UserEntity;
import com.nimvara.user.model.UserRole;
import com.nimvara.user.repository.UserRepository;
import com.nimvara.workspace.model.WorkspaceFile;
import com.nimvara.workspace.model.WorkspaceModule;
import com.nimvara.workspace.model.WorkspaceNote;
import com.nimvara.workspace.model.WorkspaceTask;
import com.nimvara.workspace.repository.WorkspaceFileRepository;
import com.nimvara.workspace.repository.WorkspaceModuleRepository;
import com.nimvara.workspace.repository.WorkspaceNoteRepository;
import com.nimvara.workspace.repository.WorkspaceTaskRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.model;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class BoardControllerIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private WorkspaceModuleRepository moduleRepository;
    @Autowired private WorkspaceNoteRepository noteRepository;
    @Autowired private WorkspaceTaskRepository taskRepository;
    @Autowired private WorkspaceFileRepository fileRepository;
    @Autowired private FocusSessionRepository focusSessionRepository;

    private UserEntity student;

    @BeforeEach
    void setup() {
        student = userRepository.findByEmail("workspace-test-student@nimvara.com")
                .orElseGet(() -> userRepository.save(UserEntity.builder()
                        .name("Workspace Test Student")
                        .email("workspace-test-student@nimvara.com")
                        .passwordHash("test-password")
                        .role(UserRole.STUDENT)
                        .age(20)
                        .jurisdiction(Jurisdiction.OTHER)
                        .parentalConsentApproved(true)
                        .emailVerified(true)
                        .enabled(true)
                        .build()));
    }

    @Test
    @DisplayName("Opening a module works even when it has no notes, tasks, or files")
    @WithMockUser(username = "workspace-test-student@nimvara.com", roles = "STUDENT")
    void emptyModuleRenders() throws Exception {
        WorkspaceModule module = moduleRepository.save(WorkspaceModule.builder()
                .userId(student.getId())
                .title("Empty Module")
                .description("Nothing inside yet")
                .build());

        mockMvc.perform(get("/boards/" + module.getId()))
                .andExpect(status().isOk())
                .andExpect(view().name("boards/detail"))
                .andExpect(model().attributeExists("board", "tasks", "notes", "files"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("No note selected")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Module progress")));
    }

    @Test
    @DisplayName("Opening a populated module renders the redesigned workspace")
    @WithMockUser(username = "workspace-test-student@nimvara.com", roles = "STUDENT")
    void populatedModuleRenders() throws Exception {
        WorkspaceModule module = moduleRepository.save(WorkspaceModule.builder()
                .userId(student.getId())
                .title("Populated Module")
                .description("Module with notes and references")
                .build());

        WorkspaceNote note = noteRepository.save(WorkspaceNote.builder()
                .workspaceModuleId(module.getId())
                .title("Lecture recap")
                .content("# Key idea\n- JVM\n- Bytecode")
                .build());

        taskRepository.save(WorkspaceTask.builder()
                .workspaceModuleId(module.getId())
                .title("Revise inheritance")
                .dueDate(LocalDate.now().plusDays(1))
                .completed(false)
                .build());

        fileRepository.save(WorkspaceFile.builder()
                .workspaceModuleId(module.getId())
                .title("Lecture slides")
                .originalFileName("slides.pdf")
                .storagePath("workspace/test/slides.pdf")
                .mimeType("application/pdf")
                .fileSizeBytes(2048L)
                .build());

        focusSessionRepository.save(FocusSession.builder()
                .userId(student.getId())
                .contextType(FocusContextType.WORKSPACE)
                .workspaceModuleId(module.getId())
                .startedAt(LocalDateTime.now())
                .status(FocusSessionStatus.ACTIVE)
                .source(FocusSessionSource.MANUAL)
                .lastEngagementState(EngagementState.FOCUSED)
                .pointsAwarded(0)
                .build());

        mockMvc.perform(get("/boards/" + module.getId()).param("note", note.getId().toString()))
                .andExpect(status().isOk())
                .andExpect(view().name("boards/detail"))
                .andExpect(model().attributeExists("selectedNote", "selectedNotePreviewHtml"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Lecture recap")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Quick tasks")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Resources")));
    }
}
