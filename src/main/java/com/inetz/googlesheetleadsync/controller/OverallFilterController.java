
package com.inetz.googlesheetleadsync.controller;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import com.inetz.googlesheetleadsync.model.ApiResponse;
import com.inetz.googlesheetleadsync.service.OverallFilterService;

@RestController
@RequestMapping("/api/dashboard/analytics")
@PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
public class OverallFilterController {

    private final OverallFilterService service;

    public OverallFilterController(
            OverallFilterService service) {

        this.service = service;
    }

    // =========================================
    // 1. DYNAMIC OVERALL FILTER
    // Example: ?name=arun&leadSource=instagram
    // =========================================

    @GetMapping("/filter")
    public ResponseEntity<ApiResponse<Map<String, Object>>> filter(
            @RequestParam Map<String, String> filters) {

        Map<String, Object> result =
            service.filterRecords(filters);

        return ResponseEntity.ok(
            ApiResponse.success(
                "Filtered records fetched successfully",
                result
            )
        );
    }

    // =========================================
    // 2. AVAILABLE DATABASE FILTER FIELDS
    // =========================================

    @GetMapping("/filter/fields")
    public ResponseEntity<ApiResponse<Map<String, Object>>> availableFields() {

        Map<String, Object> fields =
            service.getAvailableFields();

        return ResponseEntity.ok(
            ApiResponse.success(
                "Available filter fields fetched successfully",
                fields
            )
        );
    }
}
