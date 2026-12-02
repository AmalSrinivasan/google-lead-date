
package com.inetz.googlesheetleadsync.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import com.inetz.googlesheetleadsync.model.ApiResponse;
import com.inetz.googlesheetleadsync.model.CounsellorModel;
import com.inetz.googlesheetleadsync.service.CounsellorService;

@RestController
@RequestMapping("/api/counsellors")
public class CounsellorController {

    private final CounsellorService service;

    public CounsellorController(CounsellorService service) {
        this.service = service;
    }

    // =========================================
    // 1. CREATE COUNSELLOR
    // =========================================

    @PostMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public ResponseEntity<ApiResponse<CounsellorModel>> create(
            @RequestBody CounsellorModel model) {

        CounsellorModel result = service.createCounsellor(model);

        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(ApiResponse.success(
                "Counsellor created successfully",
                result
            ));
    }

    // =========================================
    // 2. GET ALL COUNSELLORS
    // =========================================

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public ResponseEntity<ApiResponse<List<CounsellorModel>>> getAll() {

        List<CounsellorModel> result =
            service.getAllCounsellors();

        return ResponseEntity.ok(
            ApiResponse.success(
                "Counsellors fetched successfully",
                result
            )
        );
    }

    // =========================================
    // 3. GET COUNSELLOR BY ID
    // =========================================

    @GetMapping("/{id}")
    @PreAuthorize(
        "hasAnyRole('SUPER_ADMIN','ADMIN') or " +
        "(hasAuthority('COUNSELLOR_VIEW') and " +
        "@accessService.canAccessCounsellor(#p0))"
    )
    public ResponseEntity<ApiResponse<CounsellorModel>> getById(
            @PathVariable Long id) {

        CounsellorModel result =
            service.getCounsellorById(id);

        return ResponseEntity.ok(
            ApiResponse.success(
                "Counsellor fetched successfully",
                result
            )
        );
    }

    // =========================================
    // 4. UPDATE COUNSELLOR
    // =========================================

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public ResponseEntity<ApiResponse<CounsellorModel>> update(
            @PathVariable Long id,
            @RequestBody CounsellorModel model) {

        CounsellorModel result =
            service.updateCounsellor(id, model);

        return ResponseEntity.ok(
            ApiResponse.success(
                "Counsellor updated successfully",
                result
            )
        );
    }

    // =========================================
    // 5. DELETE COUNSELLOR
    // =========================================

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public ResponseEntity<ApiResponse<Void>> delete(
            @PathVariable Long id) {

        service.deleteCounsellor(id);

        return ResponseEntity.ok(
            ApiResponse.<Void>success(
                "Counsellor deleted successfully",
                null
            )
        );
    }
}
