package com.nimvara.auth.controller;

import com.nimvara.user.repository.UserRepository;
import com.nimvara.user.model.UserEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import lombok.RequiredArgsConstructor;

import java.util.List;
import java.util.stream.Collectors;

@RestController
@RequiredArgsConstructor
public class DumpController {
    private final UserRepository userRepository;

    @GetMapping("/debug-users")
    public String dumpUsers() {
        List<UserEntity> users = userRepository.findAll();
        if (users.isEmpty()) {
            return "No users in DB.";
        }
        return "Users: " + users.stream().map(UserEntity::getEmail).collect(Collectors.joining(", "));
    }
}
