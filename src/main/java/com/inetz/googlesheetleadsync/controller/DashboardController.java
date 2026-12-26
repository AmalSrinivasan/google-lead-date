
package com.inetz.googlesheetleadsync.controller;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;

import com.inetz.googlesheetleadsync.model.ApiResponse;
import com.inetz.googlesheetleadsync.service.DashboardService;

@RestController
@RequestMapping("/api/dashboard")
public class DashboardController {

    private final DashboardService dashboardService;

    public DashboardController(
            DashboardService dashboardService) {

        this.dashboardService = dashboardService;
    }

    @GetMapping("/lead-breakdown")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public ApiResponse<Map<String, DashboardService.LeadCounts>> getLeadBreakdown() {
        return ApiResponse.success("Lead breakdown fetched successfully", dashboardService.getLeadBreakdown());
    }

    // =========================================
    // OVERALL DASHBOARD OVERVIEW
    // SUPER_ADMIN / ADMIN
    // =========================================

    @GetMapping("/overview")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public ResponseEntity<ApiResponse<Map<String, Object>>>
            getOverview() {

        Map<String, Object> overview =
            dashboardService.getOverview();

        return ResponseEntity.ok(
            ApiResponse.success(
                "Dashboard overview fetched successfully",
                overview
            )
        );
    }

    @GetMapping("/summary")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public ApiResponse<Map<String, Object>> summary(
            @RequestParam(defaultValue = "all") String period,
            @RequestParam(required = false) String value) {
        return ApiResponse.success("Dashboard summary fetched successfully", dashboardService.getSummary(period, value));
    }
}
