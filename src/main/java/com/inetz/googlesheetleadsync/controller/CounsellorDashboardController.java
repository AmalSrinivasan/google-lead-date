
package com.inetz.googlesheetleadsync.controller;

import java.util.List;
import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import com.inetz.googlesheetleadsync.model.ApiResponse;
import com.inetz.googlesheetleadsync.service.CounsellorDashboardService;

@RestController
@RequestMapping("/api/dashboard")
public class CounsellorDashboardController {

    private final CounsellorDashboardService service;

    public CounsellorDashboardController(
            CounsellorDashboardService service) {

        this.service = service;
    }

    @GetMapping("/counsellors/{id}/summary")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public ApiResponse<Map<String, Object>> counsellorSummary(@PathVariable Long id,
            @RequestParam(defaultValue = "all") String period, @RequestParam(required = false) String value) {
        return ApiResponse.success("Counsellor summary fetched", service.getCounsellorSummary(id, period, value));
    }

    @GetMapping("/my-performance/summary")
    @PreAuthorize("hasRole('COUNSELLOR')")
    public ApiResponse<Map<String, Object>> mySummary(
            @RequestParam(defaultValue = "all") String period, @RequestParam(required = false) String value) {
        return ApiResponse.success("Counsellor summary fetched", service.getMySummary(period, value));
    }

    // =========================================
    // 1. ALL COUNSELLORS PERFORMANCE
    // SUPER_ADMIN / ADMIN
    // =========================================

    @GetMapping("/counsellors/overall")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>>
            overallPerformance() {

        List<Map<String, Object>> result =
            service.getOverallPerformance();

        return ResponseEntity.ok(
            ApiResponse.success(
                "Overall counsellor performance fetched successfully",
                result
            )
        );
    }

    // =========================================
    // 2. SINGLE COUNSELLOR PERFORMANCE
    // SUPER_ADMIN / ADMIN
    // =========================================

    @GetMapping("/counsellors/{id}/overview")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public ResponseEntity<ApiResponse<Map<String, Object>>>
            counsellorOverview(@PathVariable Long id) {

        Map<String, Object> result =
            service.getCounsellorOverview(id);

        return ResponseEntity.ok(
            ApiResponse.success(
                "User performance fetched successfully",
                result
            )
        );
    }

    // =========================================
    // 3. LOGGED-IN COUNSELLOR PERFORMANCE
    // COUNSELLOR ONLY
    // =========================================

    @GetMapping("/my-performance")
    @PreAuthorize("hasRole('COUNSELLOR')")
    public ResponseEntity<ApiResponse<Map<String, Object>>>
            myPerformance() {

        Map<String, Object> result =
            service.getMyPerformance();

        return ResponseEntity.ok(
            ApiResponse.success(
                "My performance fetched successfully",
                result
            )
        );
    }
}
