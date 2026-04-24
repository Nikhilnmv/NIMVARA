package com.nimvara.workspace.service;

import com.nimvara.common.exception.ResourceNotFoundException;
import com.nimvara.workspace.dto.BoardCardView;
import com.nimvara.workspace.dto.NoteDto;
import com.nimvara.workspace.dto.StudyBoardDto;
import com.nimvara.workspace.dto.TaskDto;
import com.nimvara.workspace.model.WorkspaceModule;
import com.nimvara.workspace.model.WorkspaceNote;
import com.nimvara.workspace.model.WorkspaceTask;
import com.nimvara.workspace.repository.WorkspaceModuleRepository;
import com.nimvara.workspace.repository.WorkspaceNoteRepository;
import com.nimvara.workspace.repository.WorkspaceTaskRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Service layer for workspace operations (boards, tasks, notes).
 * Handles CRUD and strict ownership checks.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class WorkspaceService {

    private final WorkspaceModuleRepository workspaceModuleRepository;
    private final WorkspaceTaskRepository workspaceTaskRepository;
    private final WorkspaceNoteRepository workspaceNoteRepository;
    private final com.nimvara.workspace.repository.WorkspaceFileRepository workspaceFileRepository;
    private final com.nimvara.workspace.repository.TimetableEntryRepository timetableEntryRepository;
    private final com.nimvara.storage.FileSystemStorageService fileSystemStorageService;

    public List<WorkspaceModule> listBoardsForUser(Long userId) {
        return workspaceModuleRepository.findByUserIdOrderByCreatedAtDesc(userId);
    }

    public List<BoardCardView> listBoardCardsForUser(Long userId) {
        return workspaceModuleRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::toBoardCardView)
                .toList();
    }

    @Transactional
    public WorkspaceModule createBoard(Long userId, StudyBoardDto dto) {
        WorkspaceModule board = WorkspaceModule.builder()
                .userId(userId)
                .title(dto.getTitle())
                .description(dto.getDescription())
                .build();
        return workspaceModuleRepository.save(board);
    }

    public WorkspaceModule getBoardForUser(Long userId, Long boardId) {
        WorkspaceModule board = workspaceModuleRepository.findById(boardId)
                .orElseThrow(() -> new ResourceNotFoundException("Board not found"));
        if (!board.getUserId().equals(userId)) {
            throw new ResourceNotFoundException("Board not found");
        }
        return board;
    }

    @Transactional
    public WorkspaceModule updateBoard(Long userId, Long boardId, StudyBoardDto dto) {
        WorkspaceModule board = getBoardForUser(userId, boardId);
        board.setTitle(dto.getTitle());
        board.setDescription(dto.getDescription());
        return workspaceModuleRepository.save(board);
    }

    @Transactional
    public void deleteBoard(Long userId, Long boardId) {
        WorkspaceModule board = getBoardForUser(userId, boardId);
        
        // Cascade delete notes, tasks, and files associated with the board
        workspaceNoteRepository.deleteByWorkspaceModuleId(boardId);
        workspaceTaskRepository.deleteByWorkspaceModuleId(boardId);
        
        List<com.nimvara.workspace.model.WorkspaceFile> files = workspaceFileRepository.findByWorkspaceModuleIdOrderByCreatedAtDesc(boardId);
        for (com.nimvara.workspace.model.WorkspaceFile file : files) {
            fileSystemStorageService.delete(file.getStoragePath());
        }
        workspaceFileRepository.deleteAll(files);
        
        workspaceModuleRepository.delete(board);
    }

    // Tasks API
    public List<WorkspaceTask> getTasksForBoard(Long boardId) {
        return workspaceTaskRepository.findByWorkspaceModuleIdOrderByDueDateAscIdAsc(boardId);
    }

    @Transactional
    public WorkspaceTask addTask(Long userId, Long boardId, TaskDto dto) {
        getBoardForUser(userId, boardId); // Assert ownership

        WorkspaceTask task = WorkspaceTask.builder()
                .workspaceModuleId(boardId)
                .title(dto.getTitle())
                .dueDate(dto.getDueDate())
                .completed(false)
                .build();
        return workspaceTaskRepository.save(task);
    }

    @Transactional
    public void toggleTask(Long userId, Long boardId, Long taskId) {
        getBoardForUser(userId, boardId); // Assert ownership

        WorkspaceTask task = workspaceTaskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found"));
                
        if (!task.getWorkspaceModuleId().equals(boardId)) {
            throw new ResourceNotFoundException("Task not found on this board");
        }

        task.setCompleted(!task.getCompleted());
        task.setCompletedAt(Boolean.TRUE.equals(task.getCompleted()) ? java.time.LocalDateTime.now() : null);
        workspaceTaskRepository.save(task);
    }

    @Transactional
    public void deleteTask(Long userId, Long boardId, Long taskId) {
        getBoardForUser(userId, boardId); // Assert ownership

        WorkspaceTask task = workspaceTaskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found"));
                
        if (!task.getWorkspaceModuleId().equals(boardId)) {
            throw new ResourceNotFoundException("Task not found on this board");
        }

        workspaceTaskRepository.delete(task);
    }

    // Notes API
    public List<WorkspaceNote> getNotesForBoard(Long boardId) {
        return workspaceNoteRepository.findByWorkspaceModuleIdOrderByUpdatedAtDesc(boardId);
    }

    private BoardCardView toBoardCardView(WorkspaceModule board) {
        List<WorkspaceTask> tasks = workspaceTaskRepository.findByWorkspaceModuleIdOrderByDueDateAscIdAsc(board.getId());
        List<WorkspaceNote> notes = workspaceNoteRepository.findByWorkspaceModuleIdOrderByUpdatedAtDesc(board.getId());
        int fileCount = workspaceFileRepository.findByWorkspaceModuleIdOrderByCreatedAtDesc(board.getId()).size();
        int completedTasks = (int) tasks.stream().filter(WorkspaceTask::getCompleted).count();
        int totalTasks = tasks.size();

        return BoardCardView.builder()
                .id(board.getId())
                .title(board.getTitle())
                .description(board.getDescription())
                .createdAt(board.getCreatedAt())
                .updatedAt(board.getUpdatedAt())
                .totalTasks(totalTasks)
                .completedTasks(completedTasks)
                .pendingTasks(totalTasks - completedTasks)
                .noteCount(notes.size())
                .fileCount(fileCount)
                .build();
    }

    @Transactional
    public WorkspaceNote addNote(Long userId, Long boardId, NoteDto dto) {
        getBoardForUser(userId, boardId); // Assert ownership

        WorkspaceNote note = WorkspaceNote.builder()
                .workspaceModuleId(boardId)
                .title(dto.getTitle())
                .content(dto.getContent())
                .build();
        return workspaceNoteRepository.save(note);
    }

    @Transactional
    public WorkspaceNote updateNote(Long userId, Long boardId, Long noteId, NoteDto dto) {
        getBoardForUser(userId, boardId); // Assert ownership

        WorkspaceNote note = workspaceNoteRepository.findById(noteId)
                .orElseThrow(() -> new ResourceNotFoundException("Note not found"));

        if (!note.getWorkspaceModuleId().equals(boardId)) {
            throw new ResourceNotFoundException("Note not found on this board");
        }

        note.setTitle(dto.getTitle());
        note.setContent(dto.getContent());
        return workspaceNoteRepository.save(note);
    }

    @Transactional
    public void deleteNote(Long userId, Long boardId, Long noteId) {
        getBoardForUser(userId, boardId); // Assert ownership

        WorkspaceNote note = workspaceNoteRepository.findById(noteId)
                .orElseThrow(() -> new ResourceNotFoundException("Note not found"));

        if (!note.getWorkspaceModuleId().equals(boardId)) {
            throw new ResourceNotFoundException("Note not found on this board");
        }

        workspaceNoteRepository.delete(note);
    }

    // Files API
    public List<com.nimvara.workspace.model.WorkspaceFile> getFilesForBoard(Long boardId) {
        return workspaceFileRepository.findByWorkspaceModuleIdOrderByCreatedAtDesc(boardId);
    }

    public com.nimvara.workspace.model.WorkspaceFile getFileForUser(Long userId, Long boardId, Long fileId) {
        getBoardForUser(userId, boardId); // Assert ownership

        com.nimvara.workspace.model.WorkspaceFile file = workspaceFileRepository.findById(fileId)
                .orElseThrow(() -> new ResourceNotFoundException("File not found"));

        if (!file.getWorkspaceModuleId().equals(boardId)) {
            throw new ResourceNotFoundException("File not found on this board");
        }
        return file;
    }

    @Transactional
    public com.nimvara.workspace.model.WorkspaceFile addFile(Long userId, Long boardId, org.springframework.web.multipart.MultipartFile multipartFile, String title) {
        getBoardForUser(userId, boardId); // Assert ownership

        String subDirectory = "workspace/user_" + userId + "/module_" + boardId;
        String storagePath = fileSystemStorageService.store(multipartFile, subDirectory);

        com.nimvara.workspace.model.WorkspaceFile file = com.nimvara.workspace.model.WorkspaceFile.builder()
                .workspaceModuleId(boardId)
                .title(title == null || title.isBlank() ? multipartFile.getOriginalFilename() : title)
                .originalFileName(multipartFile.getOriginalFilename())
                .storagePath(storagePath)
                .mimeType(multipartFile.getContentType())
                .fileSizeBytes(multipartFile.getSize())
                .build();
        return workspaceFileRepository.save(file);
    }

    @Transactional
    public void deleteFile(Long userId, Long boardId, Long fileId) {
        com.nimvara.workspace.model.WorkspaceFile file = getFileForUser(userId, boardId, fileId);
        
        fileSystemStorageService.delete(file.getStoragePath());
        workspaceFileRepository.delete(file);
    }

    // Timetable API
    public List<com.nimvara.workspace.model.TimetableEntry> getTimetableForUser(Long userId) {
        return timetableEntryRepository.findByUserIdOrderByStartAtAsc(userId);
    }

    @Transactional
    public com.nimvara.workspace.model.TimetableEntry addTimetableEntry(Long userId, com.nimvara.workspace.dto.TimetableDto dto) {
        com.nimvara.workspace.model.TimetableEntry entry = com.nimvara.workspace.model.TimetableEntry.builder()
                .userId(userId)
                .title(dto.getTitle())
                .description(dto.getDescription())
                .startAt(dto.getStartAt())
                .endAt(dto.getEndAt())
                .entryType(dto.getEntryType())
                .build();
        return timetableEntryRepository.save(entry);
    }

    @Transactional
    public com.nimvara.workspace.model.TimetableEntry updateTimetableEntry(Long userId, Long entryId, com.nimvara.workspace.dto.TimetableDto dto) {
        com.nimvara.workspace.model.TimetableEntry entry = timetableEntryRepository.findById(entryId)
                .orElseThrow(() -> new ResourceNotFoundException("Timetable entry not found"));

        if (!entry.getUserId().equals(userId)) {
            throw new ResourceNotFoundException("Entry not found");
        }

        entry.setTitle(dto.getTitle());
        entry.setDescription(dto.getDescription());
        entry.setStartAt(dto.getStartAt());
        entry.setEndAt(dto.getEndAt());
        entry.setEntryType(dto.getEntryType());
        
        return timetableEntryRepository.save(entry);
    }

    @Transactional
    public void deleteTimetableEntry(Long userId, Long entryId) {
        com.nimvara.workspace.model.TimetableEntry entry = timetableEntryRepository.findById(entryId)
                .orElseThrow(() -> new ResourceNotFoundException("Timetable entry not found"));

        if (!entry.getUserId().equals(userId)) {
            throw new ResourceNotFoundException("Entry not found");
        }

        timetableEntryRepository.delete(entry);
    }
}
