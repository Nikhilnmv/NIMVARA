package com.nimvara.workspace;

import com.nimvara.common.exception.ResourceNotFoundException;
import com.nimvara.storage.FileSystemStorageService;
import com.nimvara.workspace.dto.StudyBoardDto;
import com.nimvara.workspace.dto.TimetableDto;
import com.nimvara.workspace.model.TimetableEntryType;
import com.nimvara.workspace.model.WorkspaceModule;
import com.nimvara.workspace.repository.TimetableEntryRepository;
import com.nimvara.workspace.repository.WorkspaceFileRepository;
import com.nimvara.workspace.repository.WorkspaceModuleRepository;
import com.nimvara.workspace.repository.WorkspaceNoteRepository;
import com.nimvara.workspace.repository.WorkspaceTaskRepository;
import com.nimvara.workspace.service.WorkspaceService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockMultipartFile;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class WorkspaceTests {

    @Mock
    private WorkspaceModuleRepository moduleRepository;
    @Mock
    private WorkspaceTaskRepository taskRepository;
    @Mock
    private WorkspaceNoteRepository noteRepository;
    @Mock
    private WorkspaceFileRepository fileRepository;
    @Mock
    private TimetableEntryRepository timetableEntryRepository;
    @Mock
    private FileSystemStorageService storageService;

    @InjectMocks
    private WorkspaceService workspaceService;

    private WorkspaceModule testModule;

    @BeforeEach
    void setUp() {
        testModule = WorkspaceModule.builder()
                .id(1L)
                .userId(100L)
                .title("Test Module")
                .description("Desc")
                .build();
    }

    @Test
    void testCreateModule() {
        StudyBoardDto dto = new StudyBoardDto();
        dto.setTitle("New Module");
        dto.setDescription("Test Desc");

        when(moduleRepository.save(any(WorkspaceModule.class))).thenAnswer(i -> i.getArguments()[0]);

        WorkspaceModule created = workspaceService.createBoard(100L, dto);

        assertEquals("New Module", created.getTitle());
        assertEquals(100L, created.getUserId());
        verify(moduleRepository).save(any(WorkspaceModule.class));
    }

    @Test
    void testGetModuleRespectsOwnership() {
        when(moduleRepository.findById(1L)).thenReturn(Optional.of(testModule));

        // Valid owner
        WorkspaceModule retrieved = workspaceService.getBoardForUser(100L, 1L);
        assertNotNull(retrieved);

        // Invalid owner throws exception
        assertThrows(ResourceNotFoundException.class, () -> workspaceService.getBoardForUser(999L, 1L));
    }

    @Test
    void testFileUploadOwnership() {
        when(moduleRepository.findById(1L)).thenReturn(Optional.of(testModule));
        when(storageService.store(any(), anyString())).thenReturn("test/path");
        when(fileRepository.save(any())).thenAnswer(i -> i.getArguments()[0]);

        MockMultipartFile mockFile = new MockMultipartFile("file", "test.pdf", "application/pdf", "dummy data".getBytes());

        // Should allow upload for correct user
        assertDoesNotThrow(() -> workspaceService.addFile(100L, 1L, mockFile, "My Test File"));
        verify(storageService).store(any(), anyString());

        // Should deny upload for wrong user
        assertThrows(ResourceNotFoundException.class, () -> workspaceService.addFile(999L, 1L, mockFile, "Hacker File"));
    }

    @Test
    void testTimetableCreate() {
        TimetableDto dto = TimetableDto.builder()
                .title("Math Study")
                .startAt(LocalDateTime.now())
                .endAt(LocalDateTime.now().plusHours(1))
                .entryType(TimetableEntryType.STUDY)
                .build();

        when(timetableEntryRepository.save(any())).thenAnswer(i -> i.getArguments()[0]);

        var created = workspaceService.addTimetableEntry(100L, dto);

        assertEquals("Math Study", created.getTitle());
        assertEquals(100L, created.getUserId());
    }
}
