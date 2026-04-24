package com.nimvara.workspace.controller;

import com.nimvara.user.model.UserEntity;
import com.nimvara.user.repository.UserRepository;
import com.nimvara.workspace.dto.TaskDto;
import com.nimvara.workspace.service.WorkspaceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping("/boards/{boardId}/tasks")
@RequiredArgsConstructor
public class TaskController {

    private final WorkspaceService workspaceService;
    private final UserRepository userRepository;

    private Long getUserId(Authentication auth) {
        UserEntity user = userRepository.findByEmail(auth.getName()).orElseThrow();
        return user.getId();
    }

    private String redirectToBoard(Long boardId, Long noteId) {
        return noteId == null ? "redirect:/boards/" + boardId : "redirect:/boards/" + boardId + "?note=" + noteId;
    }

    @PostMapping
    public String addTask(@PathVariable Long boardId,
                          @Valid @ModelAttribute("task") TaskDto taskDto,
                          BindingResult result,
                          Authentication auth,
                          @RequestParam(value = "note", required = false) Long noteId,
                          RedirectAttributes redirectAttributes) {
        if (result.hasErrors()) {
            redirectAttributes.addFlashAttribute("taskError", result.getFieldError().getDefaultMessage());
            return redirectToBoard(boardId, noteId);
        }
        
        Long userId = getUserId(auth);
        workspaceService.addTask(userId, boardId, taskDto);
        return redirectToBoard(boardId, noteId);
    }

    @PostMapping("/{taskId}/toggle")
    public String toggleTask(@PathVariable Long boardId,
                             @PathVariable Long taskId,
                             @RequestParam(value = "note", required = false) Long noteId,
                             Authentication auth) {
        Long userId = getUserId(auth);
        workspaceService.toggleTask(userId, boardId, taskId);
        return redirectToBoard(boardId, noteId);
    }

    @PostMapping("/{taskId}/delete")
    public String deleteTask(@PathVariable Long boardId,
                             @PathVariable Long taskId,
                             @RequestParam(value = "note", required = false) Long noteId,
                             Authentication auth) {
        Long userId = getUserId(auth);
        workspaceService.deleteTask(userId, boardId, taskId);
        return redirectToBoard(boardId, noteId);
    }
}
