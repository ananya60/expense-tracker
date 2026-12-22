package com.expensetracker.controller;

import com.expensetracker.dto.UserSummary;
import com.expensetracker.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
@Tag(name = "Admin")
public class AdminController {

    private final UserService userService;

    @GetMapping("/users")
    @Operation(summary = "List all users (ADMIN only)")
    public List<UserSummary> users() {
        return userService.getAllUsers();
    }
}
