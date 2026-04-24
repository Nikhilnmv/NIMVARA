package com.nimvara.workspace.controller;

import com.nimvara.user.model.UserEntity;
import com.nimvara.user.repository.UserRepository;
import com.nimvara.workspace.dto.NoteDto;
import com.nimvara.workspace.service.WorkspaceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

@Controller
@RequestMapping("/boards/{boardId}/notes")
@RequiredArgsConstructor
public class NoteController {

    private final WorkspaceService workspaceService;
    private final UserRepository userRepository;

    private Long getUserId(Authentication auth) {
        UserEntity user = userRepository.findByEmail(auth.getName()).orElseThrow();
        return user.getId();
    }

    private String redirectToBoard(Long boardId, Long noteId, boolean editMode) {
        if (noteId == null) {
            return "redirect:/boards/" + boardId;
        }
        return "redirect:/boards/" + boardId + "?note=" + noteId + (editMode ? "&edit=true" : "");
    }

    @PostMapping
    public String addNote(@PathVariable Long boardId,
                          @Valid @ModelAttribute("note") NoteDto noteDto,
                          BindingResult result,
                          Authentication auth,
                          RedirectAttributes redirectAttributes) {
        if (result.hasErrors()) {
            redirectAttributes.addFlashAttribute("noteError", result.getFieldError().getDefaultMessage());
            return "redirect:/boards/" + boardId;
        }
        
        Long userId = getUserId(auth);
        var note = workspaceService.addNote(userId, boardId, noteDto);
        return redirectToBoard(boardId, note.getId(), true);
    }

    @PostMapping("/{noteId}")
    public String updateNote(@PathVariable Long boardId,
                             @PathVariable Long noteId,
                             @Valid @ModelAttribute("note") NoteDto noteDto,
                             BindingResult result,
                             Authentication auth,
                             RedirectAttributes redirectAttributes) {
        if (result.hasErrors()) {
            redirectAttributes.addFlashAttribute("noteError", result.getFieldError().getDefaultMessage());
            return redirectToBoard(boardId, noteId, true);
        }

        Long userId = getUserId(auth);
        workspaceService.updateNote(userId, boardId, noteId, noteDto);
        return redirectToBoard(boardId, noteId, false);
    }

    @PostMapping("/{noteId}/delete")
    public String deleteNote(@PathVariable Long boardId,
                             @PathVariable Long noteId,
                             Authentication auth) {
        Long userId = getUserId(auth);
        workspaceService.deleteNote(userId, boardId, noteId);
        List<com.nimvara.workspace.model.WorkspaceNote> remainingNotes = workspaceService.getNotesForBoard(boardId);
        Long nextNoteId = remainingNotes.isEmpty() ? null : remainingNotes.get(0).getId();
        return redirectToBoard(boardId, nextNoteId, false);
    }
}
