package com.nimvara.workspace.controller;

import com.nimvara.user.model.UserEntity;
import com.nimvara.user.repository.UserRepository;
import com.nimvara.workspace.dto.TimetableDto;
import com.nimvara.workspace.model.TimetableEntry;
import com.nimvara.workspace.model.TimetableEntryType;
import com.nimvara.workspace.service.WorkspaceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Controller
@RequestMapping("/timetable")
@RequiredArgsConstructor
public class TimetableController {

    private final WorkspaceService workspaceService;
    private final UserRepository userRepository;

    private Long getUserId(Authentication auth) {
        UserEntity user = userRepository.findByEmail(auth.getName()).orElseThrow();
        return user.getId();
    }

    @GetMapping
    public String listEntries(Authentication auth, Model model) {
        Long userId = getUserId(auth);
        List<TimetableEntry> entries = workspaceService.getTimetableForUser(userId);
        model.addAttribute("entries", entries);
        model.addAttribute("pageTitle", "Study Timetable");
        return "timetable/list";
    }

    @GetMapping("/new")
    public String showCreateForm(Model model) {
        model.addAttribute("entry", new TimetableDto());
        model.addAttribute("entryTypes", TimetableEntryType.values());
        model.addAttribute("pageTitle", "Add Timetable Entry");
        return "timetable/new";
    }

    @PostMapping
    public String createEntry(@Valid @ModelAttribute("entry") TimetableDto dto,
                              BindingResult result,
                              Authentication auth,
                              Model model) {
        if (result.hasErrors()) {
            model.addAttribute("entryTypes", TimetableEntryType.values());
            model.addAttribute("pageTitle", "Add Timetable Entry");
            return "timetable/new";
        }

        Long userId = getUserId(auth);
        workspaceService.addTimetableEntry(userId, dto);
        return "redirect:/timetable";
    }

    @GetMapping("/{entryId}/edit")
    public String showEditForm(@PathVariable Long entryId, Authentication auth, Model model) {
        Long userId = getUserId(auth);
        List<TimetableEntry> entries = workspaceService.getTimetableForUser(userId);
        TimetableEntry entry = entries.stream()
                .filter(e -> e.getId().equals(entryId))
                .findFirst()
                .orElseThrow();

        TimetableDto dto = TimetableDto.builder()
                .title(entry.getTitle())
                .description(entry.getDescription())
                .startAt(entry.getStartAt())
                .endAt(entry.getEndAt())
                .entryType(entry.getEntryType())
                .build();

        model.addAttribute("entryId", entryId);
        model.addAttribute("entry", dto);
        model.addAttribute("entryTypes", TimetableEntryType.values());
        model.addAttribute("pageTitle", "Edit Timetable Entry");
        return "timetable/edit";
    }

    @PostMapping("/{entryId}")
    public String updateEntry(@PathVariable Long entryId,
                              @Valid @ModelAttribute("entry") TimetableDto dto,
                              BindingResult result,
                              Authentication auth,
                              Model model) {
        if (result.hasErrors()) {
            model.addAttribute("entryId", entryId);
            model.addAttribute("entryTypes", TimetableEntryType.values());
            model.addAttribute("pageTitle", "Edit Timetable Entry");
            return "timetable/edit";
        }

        Long userId = getUserId(auth);
        workspaceService.updateTimetableEntry(userId, entryId, dto);
        return "redirect:/timetable";
    }

    @PostMapping("/{entryId}/delete")
    public String deleteEntry(@PathVariable Long entryId, Authentication auth) {
        Long userId = getUserId(auth);
        workspaceService.deleteTimetableEntry(userId, entryId);
        return "redirect:/timetable";
    }
}
