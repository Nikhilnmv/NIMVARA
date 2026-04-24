package com.nimvara.workspace.controller;

import com.nimvara.user.model.UserEntity;
import com.nimvara.user.repository.UserRepository;
import com.nimvara.workspace.model.WorkspaceFile;
import com.nimvara.workspace.service.WorkspaceService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.nio.file.Path;
import java.nio.file.Paths;

@Controller
@RequestMapping("/boards/{boardId}/files")
@RequiredArgsConstructor
public class WorkspaceFileController {

    private final WorkspaceService workspaceService;
    private final UserRepository userRepository;

    @Value("${app.storage.location:uploads}")
    private String storageLocation;

    private Long getUserId(Authentication auth) {
        UserEntity user = userRepository.findByEmail(auth.getName()).orElseThrow();
        return user.getId();
    }

    private String redirectToBoard(Long boardId, Long noteId) {
        return noteId == null ? "redirect:/boards/" + boardId : "redirect:/boards/" + boardId + "?note=" + noteId;
    }

    @PostMapping
    public String uploadFile(@PathVariable Long boardId,
                             @RequestParam("file") MultipartFile file,
                             @RequestParam(value = "title", required = false) String title,
                             @RequestParam(value = "note", required = false) Long noteId,
                             Authentication auth,
                             RedirectAttributes redirectAttributes) {
        if (file.isEmpty()) {
            redirectAttributes.addFlashAttribute("fileError", "Please select a file to upload.");
            return redirectToBoard(boardId, noteId);
        }

        try {
            Long userId = getUserId(auth);
            workspaceService.addFile(userId, boardId, file, title);
        } catch (Exception e) {
            redirectAttributes.addFlashAttribute("fileError", "Could not upload the file: " + e.getMessage());
        }
        
        return redirectToBoard(boardId, noteId);
    }

    @PostMapping("/{fileId}/delete")
    public String deleteFile(@PathVariable Long boardId,
                             @PathVariable Long fileId,
                             @RequestParam(value = "note", required = false) Long noteId,
                             Authentication auth) {
        Long userId = getUserId(auth);
        workspaceService.deleteFile(userId, boardId, fileId);
        return redirectToBoard(boardId, noteId);
    }

    @GetMapping("/{fileId}/preview")
    public String previewFile(@PathVariable Long boardId,
                              @PathVariable Long fileId,
                              @RequestParam(value = "note", required = false) Long noteId,
                              Authentication auth,
                              Model model) {
        Long userId = getUserId(auth);
        WorkspaceFile workspaceFile = workspaceService.getFileForUser(userId, boardId, fileId);
        var board = workspaceService.getBoardForUser(userId, boardId);

        String mimeType = workspaceFile.getMimeType() != null ? workspaceFile.getMimeType().toLowerCase() : "";
        boolean imagePreview = mimeType.startsWith("image/");
        boolean pdfPreview = mimeType.equals(MediaType.APPLICATION_PDF_VALUE);
        boolean textPreview = mimeType.startsWith("text/") || mimeType.equals(MediaType.APPLICATION_JSON_VALUE);
        boolean audioPreview = mimeType.startsWith("audio/");
        boolean videoPreview = mimeType.startsWith("video/");
        boolean previewable = imagePreview || pdfPreview || textPreview || audioPreview || videoPreview;

        model.addAttribute("pageTitle", "File Preview");
        model.addAttribute("board", board);
        model.addAttribute("workspaceFile", workspaceFile);
        model.addAttribute("previewUrl", "/boards/" + boardId + "/files/" + fileId + "/content");
        model.addAttribute("backToModuleUrl", noteId == null
                ? "/boards/" + boardId
                : "/boards/" + boardId + "?note=" + noteId);
        model.addAttribute("previewable", previewable);
        model.addAttribute("imagePreview", imagePreview);
        model.addAttribute("pdfPreview", pdfPreview);
        model.addAttribute("textPreview", textPreview);
        model.addAttribute("audioPreview", audioPreview);
        model.addAttribute("videoPreview", videoPreview);
        return "boards/file-preview";
    }

    @GetMapping("/{fileId}/content")
    public ResponseEntity<Resource> streamFile(@PathVariable Long boardId,
                                               @PathVariable Long fileId,
                                               Authentication auth) {
        Long userId = getUserId(auth);
        WorkspaceFile workspaceFile = workspaceService.getFileForUser(userId, boardId, fileId);

        Path filePath = Paths.get(storageLocation).resolve(workspaceFile.getStoragePath()).normalize();
        Resource resource = new FileSystemResource(filePath.toFile());

        if (!resource.exists() || !resource.isReadable()) {
            return ResponseEntity.notFound().build();
        }

        String mimeType = workspaceFile.getMimeType();
        if (mimeType == null || mimeType.isBlank()) {
            mimeType = MediaType.APPLICATION_OCTET_STREAM_VALUE;
        }

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(mimeType))
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + workspaceFile.getOriginalFileName() + "\"")
                .body(resource);
    }

    @GetMapping("/{fileId}/download")
    public ResponseEntity<Resource> downloadFile(@PathVariable Long boardId,
                                                 @PathVariable Long fileId,
                                                 Authentication auth) {
        Long userId = getUserId(auth);
        WorkspaceFile workspaceFile = workspaceService.getFileForUser(userId, boardId, fileId);

        Path filePath = Paths.get(storageLocation).resolve(workspaceFile.getStoragePath()).normalize();
        Resource resource = new FileSystemResource(filePath.toFile());

        if (!resource.exists() || !resource.isReadable()) {
            return ResponseEntity.notFound().build();
        }

        String mimeType = workspaceFile.getMimeType();
        if (mimeType == null) {
            mimeType = MediaType.APPLICATION_OCTET_STREAM_VALUE;
        }

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(mimeType))
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + workspaceFile.getOriginalFileName() + "\"")
                .body(resource);
    }
}
