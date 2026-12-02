
package com.inetz.googlesheetleadsync.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

import com.inetz.googlesheetleadsync.model.ApiResponse;
import com.inetz.googlesheetleadsync.service.AuthService;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    // =========================================
    // LOGIN REQUEST
    // =========================================

    public record LoginRequest(
        @NotBlank
        @Email
        String email,

        @NotBlank
        String password
    ) {}

    // =========================================
    // REFRESH TOKEN REQUEST
    // =========================================

    public record RefreshRequest(
        @NotBlank
        String refreshToken
    ) {}

    // =========================================
    // 1. LOGIN API
    // =========================================

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthService.Tokens>> login(
            @Valid @RequestBody LoginRequest request) {

        AuthService.Tokens tokens = authService.login(
            request.email(),
            request.password()
        );

        return ResponseEntity.ok(
            ApiResponse.success(
                "Login successful",
                tokens
            )
        );
    }

    // =========================================
    // 2. REFRESH TOKEN API
    // =========================================

    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<AuthService.Tokens>> refresh(
            @Valid @RequestBody RefreshRequest request) {

        AuthService.Tokens tokens = authService.refresh(
            request.refreshToken()
        );

        return ResponseEntity.ok(
            ApiResponse.success(
                "Token refreshed successfully",
                tokens
            )
        );
    }
}
