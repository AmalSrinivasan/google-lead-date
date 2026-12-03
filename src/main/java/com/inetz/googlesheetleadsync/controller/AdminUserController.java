
package com.inetz.googlesheetleadsync.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import com.inetz.googlesheetleadsync.model.ApiResponse;
import com.inetz.googlesheetleadsync.service.UserService;
import com.inetz.googlesheetleadsync.service.UserService.CreateUserRequest;
import com.inetz.googlesheetleadsync.service.UserService.UserResponse;

@RestController
@RequestMapping("/api/admin/users")
@PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
public class AdminUserController {

    private final UserService userService;

    public AdminUserController(UserService userService) {
        this.userService = userService;
    }

    // 1. CREATE USER

    @PostMapping
    public ResponseEntity<ApiResponse<UserResponse>> createUser(
            @RequestBody CreateUserRequest request) {

        UserResponse result = userService.createUser(request);

        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(ApiResponse.success(
                "User created successfully",
                result
            ));
    }

    // 2. GET ALL USERS

    @GetMapping
    public ResponseEntity<ApiResponse<List<UserResponse>>> getAllUsers() {

        return ResponseEntity.ok(
            ApiResponse.success(
                "Users fetched successfully",
                userService.getAllUsers()
            )
        );
    }

    // 3. GET USER BY ID

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<UserResponse>> getUserById(
            @PathVariable Long id) {

        return ResponseEntity.ok(
            ApiResponse.success(
                "User fetched successfully",
                userService.getById(id)
            )
        );
    }

    // 4. DEACTIVATE USER

    @PatchMapping("/{id}/deactivate")
    public ResponseEntity<ApiResponse<UserResponse>> deactivateUser(
            @PathVariable Long id) {

        return ResponseEntity.ok(
            ApiResponse.success(
                "User deactivated successfully",
                userService.deactivateUser(id)
            )
        );
    }

    // 5. ACTIVATE USER

    @PatchMapping("/{id}/activate")
    public ResponseEntity<ApiResponse<UserResponse>> activateUser(
            @PathVariable Long id) {

        return ResponseEntity.ok(
            ApiResponse.success(
                "User activated successfully",
                userService.activateUser(id)
            )
        );
    }

    @PatchMapping("/{id}")
    public ResponseEntity<ApiResponse<UserResponse>> updateUser(
            @PathVariable Long id,
            @RequestBody UserService.UpdateUserRequest request) {
        return ResponseEntity.ok(ApiResponse.success(
            "User updated successfully", userService.updateUser(id, request)));
    }
}
