
package com.inetz.googlesheetleadsync.controller;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

import com.inetz.googlesheetleadsync.model.ApiResponse;
import com.inetz.googlesheetleadsync.service.AuthService;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private static final String REFRESH_COOKIE = "refresh_token";
    private final AuthService authService;
    private final String frontendOrigin;
    private final boolean secure;
    private final String sameSite;
    private final Duration refreshLifetime;

    public AuthController(AuthService authService,
            @Value("${app.cors.allowed-origin:http://localhost:5173}") String frontendOrigin,
            @Value("${app.auth.cookie.secure:true}") boolean secure,
            @Value("${app.auth.cookie.same-site:Lax}") String sameSite,
            @Value("${jwt.refresh-expiration}") long refreshExpiry) {
        this.authService = authService;
        this.frontendOrigin = frontendOrigin;
        this.secure = secure;
        this.sameSite = sameSite;
        this.refreshLifetime = Duration.ofMillis(refreshExpiry);
        if ("None".equalsIgnoreCase(sameSite) && !secure) {
            throw new IllegalArgumentException("SameSite=None requires a Secure refresh cookie");
        }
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

    public record AccessToken(String tokenType, String accessToken, long expiresIn) {}

    // =========================================
    // 1. LOGIN API
    // =========================================

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AccessToken>> login(
            @Valid @RequestBody LoginRequest request,
            @RequestHeader(name = HttpHeaders.ORIGIN, required = false) String origin) {
        checkOrigin(origin);
        return withTokens("Login successful", authService.login(request.email(), request.password()));
    }

    // =========================================
    // 2. REFRESH TOKEN API
    // =========================================

    @PostMapping("/refresh")
    public ResponseEntity<ApiResponse<AccessToken>> refresh(
            @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken,
            @RequestHeader(name = HttpHeaders.ORIGIN, required = false) String origin) {
        checkOrigin(origin);
        return withTokens("Token refreshed successfully", authService.refresh(refreshToken));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(name = REFRESH_COOKIE, required = false) String refreshToken,
            @RequestHeader(name = HttpHeaders.ORIGIN, required = false) String origin) {
        checkOrigin(origin);
        authService.logout(refreshToken);
        return ResponseEntity.noContent()
            .cacheControl(CacheControl.noStore())
            .header(HttpHeaders.SET_COOKIE, cookie("", Duration.ZERO).toString())
            .build();
    }

    private void checkOrigin(String origin) {
        if (origin == null ? "None".equalsIgnoreCase(sameSite) : !frontendOrigin.equals(origin)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Request origin is not allowed");
        }
    }

    private ResponseEntity<ApiResponse<AccessToken>> withTokens(String message, AuthService.Tokens tokens) {
        return ResponseEntity.ok()
            .cacheControl(CacheControl.noStore())
            .header(HttpHeaders.SET_COOKIE, cookie(tokens.refreshToken(), refreshLifetime).toString())
            .body(ApiResponse.success(message, new AccessToken(tokens.tokenType(), tokens.accessToken(), tokens.expiresIn())));
    }

    private ResponseCookie cookie(String value, Duration maxAge) {
        return ResponseCookie.from(REFRESH_COOKIE, value)
            .httpOnly(true)
            .secure(secure)
            .sameSite(sameSite)
            .path("/api/auth")
            .maxAge(maxAge)
            .build();
    }
}
