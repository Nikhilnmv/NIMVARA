package com.nimvara.workspace.controller;

import com.nimvara.focus.model.FocusSession;
import com.nimvara.focus.service.FocusSessionService;
import com.nimvara.user.model.UserEntity;
import com.nimvara.user.repository.UserRepository;
import com.nimvara.workspace.dto.StudyBoardDto;
import com.nimvara.workspace.model.WorkspaceModule;
import com.nimvara.workspace.model.WorkspaceNote;
import com.nimvara.workspace.model.WorkspaceTask;
import com.nimvara.workspace.model.WorkspaceFile;
import com.nimvara.workspace.service.WorkspaceService;
import com.nimvara.workspace.util.WorkspaceNotePreviewFormatter;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

@Controller
@RequestMapping("/boards")
@RequiredArgsConstructor
public class BoardController {

    private static final DateTimeFormatter NOTE_UPDATED_FORMATTER = DateTimeFormatter.ofPattern("MMM dd, h:mm a");

    private final WorkspaceService workspaceService;
    private final UserRepository userRepository;
    private final FocusSessionService focusService;

    private Long getUserId(Authentication auth) {
        UserEntity user = userRepository.findByEmail(auth.getName()).orElseThrow();
        return user.getId();
    }

    @GetMapping
    public String listBoards(Authentication auth, Model model) {
        Long userId = getUserId(auth);
        var boards = workspaceService.listBoardCardsForUser(userId);
        model.addAttribute("boards", boards);
        model.addAttribute("pageTitle", "My Modules");
        return "boards/list";
    }

    @GetMapping("/new")
    public String showCreateForm(Model model) {
        model.addAttribute("board", new StudyBoardDto());
        model.addAttribute("pageTitle", "Create Module");
        return "boards/new";
    }

    @PostMapping
    public String createBoard(@Valid @ModelAttribute("board") StudyBoardDto dto,
                              BindingResult result,
                              Authentication auth,
                              Model model) {
        if (result.hasErrors()) {
            model.addAttribute("pageTitle", "Create Module");
            return "boards/new";
        }
        
        Long userId = getUserId(auth);
        WorkspaceModule created = workspaceService.createBoard(userId, dto);
        return "redirect:/boards/" + created.getId();
    }

    @GetMapping("/{boardId}")
    public String viewBoard(@PathVariable Long boardId,
                            @RequestParam(value = "note", required = false) Long selectedNoteId,
                            @RequestParam(value = "edit", defaultValue = "false") boolean editMode,
                            Authentication auth,
                            Model model) {
        Long userId = getUserId(auth);
        WorkspaceModule board = workspaceService.getBoardForUser(userId, boardId);
        List<WorkspaceTask> tasks = workspaceService.getTasksForBoard(boardId);
        List<WorkspaceNote> notes = workspaceService.getNotesForBoard(boardId);
        List<WorkspaceFile> files = workspaceService.getFilesForBoard(boardId);
        WorkspaceNote selectedNote = resolveSelectedNote(notes, selectedNoteId);
        long completedTaskCount = tasks.stream().filter(WorkspaceTask::getCompleted).count();
        long pendingTaskCount = tasks.stream().filter(task -> !Boolean.TRUE.equals(task.getCompleted())).count();
        int totalTasks = tasks.size();
        int taskCompletionPercent = totalTasks == 0 ? 0 : (int) ((completedTaskCount * 100) / totalTasks);

        // Check for active session
        Optional<FocusSession> activeSession = focusService.getActiveSession(userId);
        activeSession.ifPresent(session -> {
            if (session.getContextType() == com.nimvara.focus.model.FocusContextType.WORKSPACE
                    && Objects.equals(session.getWorkspaceModuleId(), boardId)) {
                model.addAttribute("activeSession", session);
            } else {
                model.addAttribute("otherActiveSession", session);
            }
        });

        model.addAttribute("board", board);
        model.addAttribute("tasks", tasks);
        model.addAttribute("notes", notes);
        model.addAttribute("files", files);
        model.addAttribute("selectedNote", selectedNote);
        model.addAttribute("selectedNoteId", selectedNote != null ? selectedNote.getId() : null);
        model.addAttribute("noteEditMode", selectedNote != null && editMode);
        model.addAttribute("pendingTaskCount", pendingTaskCount);
        model.addAttribute("completedTaskCount", completedTaskCount);
        model.addAttribute("totalTaskCount", totalTasks);
        model.addAttribute("taskCompletionPercent", taskCompletionPercent);
        model.addAttribute("noteSummaries", buildNoteSummaries(notes));
        model.addAttribute("filePreviewKinds", buildFilePreviewKinds(files));
        model.addAttribute("fileSizeLabels", buildFileSizeLabels(files));
        model.addAttribute("selectedNotePreviewHtml", selectedNote != null
                ? WorkspaceNotePreviewFormatter.toHtml(selectedNote.getContent())
                : null);
        model.addAttribute("hasAnyActiveSession", activeSession.isPresent());
        model.addAttribute("pageTitle", board.getTitle());
        return "boards/detail";
    }

    private WorkspaceNote resolveSelectedNote(List<WorkspaceNote> notes, Long selectedNoteId) {
        if (notes.isEmpty()) {
            return null;
        }

        if (selectedNoteId != null) {
            return notes.stream()
                    .filter(note -> note.getId().equals(selectedNoteId))
                    .findFirst()
                    .orElse(notes.get(0));
        }

        return notes.get(0);
    }

    private Map<Long, String> buildNoteSummaries(List<WorkspaceNote> notes) {
        Map<Long, String> summaries = new LinkedHashMap<>();
        for (WorkspaceNote note : notes) {
            summaries.put(note.getId(), WorkspaceNotePreviewFormatter.summarize(note.getContent()));
        }
        return summaries;
    }

    private Map<Long, String> buildFilePreviewKinds(List<WorkspaceFile> files) {
        Map<Long, String> previewKinds = new LinkedHashMap<>();
        for (WorkspaceFile file : files) {
            String mimeType = file.getMimeType() != null ? file.getMimeType().toLowerCase() : "";
            String kind = "unsupported";
            if (mimeType.startsWith("image/")) {
                kind = "image";
            } else if (mimeType.equals("application/pdf") || mimeType.startsWith("text/") || mimeType.equals("application/json")) {
                kind = "frame";
            } else if (mimeType.startsWith("audio/")) {
                kind = "audio";
            } else if (mimeType.startsWith("video/")) {
                kind = "video";
            }
            previewKinds.put(file.getId(), kind);
        }
        return previewKinds;
    }

    private Map<Long, String> buildFileSizeLabels(List<WorkspaceFile> files) {
        Map<Long, String> sizeLabels = new LinkedHashMap<>();
        for (WorkspaceFile file : files) {
            String sizeLabel = humanReadableBytes(file.getFileSizeBytes());
            if (file.getUpdatedAt() != null) {
                sizeLabels.put(file.getId(), sizeLabel + " · Updated " + file.getUpdatedAt().format(NOTE_UPDATED_FORMATTER));
            } else {
                sizeLabels.put(file.getId(), sizeLabel);
            }
        }
        return sizeLabels;
    }

    private String humanReadableBytes(Long bytes) {
        if (bytes == null || bytes <= 0) {
            return "Unknown size";
        }

        double value = bytes.doubleValue();
        String[] units = {"B", "KB", "MB", "GB"};
        int unitIndex = 0;
        while (value >= 1024 && unitIndex < units.length - 1) {
            value /= 1024;
            unitIndex += 1;
        }

        if (unitIndex == 0) {
            return (long) value + " " + units[unitIndex];
        }
        return String.format("%.1f %s", value, units[unitIndex]);
    }

    @GetMapping("/{boardId}/edit")
    public String showEditForm(@PathVariable Long boardId, Authentication auth, Model model) {
        Long userId = getUserId(auth);
        WorkspaceModule board = workspaceService.getBoardForUser(userId, boardId);
        
        StudyBoardDto dto = new StudyBoardDto();
        dto.setTitle(board.getTitle());
        dto.setDescription(board.getDescription());
        
        model.addAttribute("boardId", boardId);
        model.addAttribute("board", dto);
        model.addAttribute("pageTitle", "Edit Module");
        return "boards/edit";
    }

    @PostMapping("/{boardId}")
    public String updateBoard(@PathVariable Long boardId,
                              @Valid @ModelAttribute("board") StudyBoardDto dto,
                              BindingResult result,
                              Authentication auth,
                              Model model) {
        if (result.hasErrors()) {
            model.addAttribute("boardId", boardId);
            model.addAttribute("pageTitle", "Edit Module");
            return "boards/edit";
        }
        
        Long userId = getUserId(auth);
        workspaceService.updateBoard(userId, boardId, dto);
        return "redirect:/boards/" + boardId;
    }

    @PostMapping("/{boardId}/delete")
    public String deleteBoard(@PathVariable Long boardId, Authentication auth) {
        Long userId = getUserId(auth);
        workspaceService.deleteBoard(userId, boardId);
        return "redirect:/boards";
    }
}
