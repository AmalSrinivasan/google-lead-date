
package com.inetz.googlesheetleadsync.controller;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;

import com.inetz.googlesheetleadsync.model.ApiResponse;
import com.inetz.googlesheetleadsync.service.AiAssistantService;

@RestController
@RequestMapping("/api/ai")
public class AiAssistantController {

    private final AiAssistantService service;

    public AiAssistantController(
            AiAssistantService service) {

        this.service = service;
    }

    // =========================================
    // AI QUESTION REQUEST
    // =========================================

    public record AskRequest(
        @NotBlank(message = "Please enter your LMS question.")
        String question
    ) {}

    // =========================================
    // 1. ASK AI ASSISTANT
    // SUPER_ADMIN / ADMIN
    // =========================================

    @PostMapping("/ask")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public ResponseEntity<ApiResponse<Map<String, String>>> ask(
            @Valid @RequestBody AskRequest request) {

        if (request == null ||
                request.question() == null ||
                request.question().isBlank()) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Please enter your LMS question."
            );
        }

        String answer = service.askQuestion(
            request.question().trim()
        );

        Map<String, String> result = Map.of(
            "answer", answer
        );

        return ResponseEntity.ok(
            ApiResponse.success(
                "AI assistant response generated successfully",
                result
            )
        );
    }
}
