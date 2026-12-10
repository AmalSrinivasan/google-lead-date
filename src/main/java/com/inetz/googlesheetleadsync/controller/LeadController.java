
package com.inetz.googlesheetleadsync.controller;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.domain.Sort;
import java.util.Map;
import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.inetz.googlesheetleadsync.model.ApiResponse;
import com.inetz.googlesheetleadsync.model.LeadModel;
import com.inetz.googlesheetleadsync.service.LeadService;
import com.inetz.googlesheetleadsync.utils.LeadExcelReader;

@RestController
@RequestMapping("/api/leads")
public class LeadController {

    private static final String CAN_TRANSFER_LEADS = "hasAnyRole('SUPER_ADMIN','ADMIN') or " +
        "(hasRole('COUNSELLOR') and hasAuthority('LEAD_TRANSFER'))";

    private final LeadService service;

    @Value("${leads.webhook.secret}")
    private String webhookSecret;

    private static final String SPREADSHEET_ID =
        "19eqTCATcP8qAb9C8J2nTM0fQ2WY7hbFR7GuY15BZLyE";

    private static final Set<String> ALLOWED_SHEETS =
        Set.of("whatsapp", "instagram", "internshipsite");

    public LeadController(LeadService service) {
        this.service = service;
    }

    // =========================================
    // 1. GOOGLE SHEET LEAD SYNC
    // =========================================

    @PostMapping("/google-sheet")
    public ResponseEntity<String> googleSheet(
            @RequestHeader("X-Webhook-Secret") String secret,
            @RequestBody LeadModel model) {

        if (!webhookSecret.equals(secret)) {

            throw new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Invalid webhook secret"
            );
        }

        if (model == null
                || !SPREADSHEET_ID.equals(
                    model.getSpreadsheetId())
                || model.getSheetName() == null
                || !ALLOWED_SHEETS.contains(
                    model.getSheetName())) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Invalid spreadsheet or tab"
            );
        }

        // Keep String response for existing Apps Script.
        return ResponseEntity.ok(
            service.saveFromGoogleSheet(model)
        );
    }

    // =========================================
    // 2. CREATE LEAD
    // =========================================

    @PostMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','COUNSELLOR')")
    public ResponseEntity<ApiResponse<LeadModel>> create(
            @RequestBody LeadModel model) {

        LeadModel saved = service.createLead(model);

        return ResponseEntity
            .status(HttpStatus.CREATED)
            .body(ApiResponse.success(
                "Lead created successfully",
                saved
            ));
    }

    @PostMapping(path = "/import-excel", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','COUNSELLOR')")
    public ApiResponse<LeadService.ExcelImportResult> importExcel(
            @RequestParam MultipartFile file,
            @RequestParam(required = false) Long counsellorId) {
        return ApiResponse.success("Excel lead import completed",
            service.importExcelLeads(LeadExcelReader.read(file), counsellorId));
    }

    // =========================================
    // 3. GET ALL LEADS
    // =========================================

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public ResponseEntity<ApiResponse<Page<LeadModel>>> getAll(@PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {

        return ResponseEntity.ok(
            ApiResponse.success(
                "Leads fetched successfully",
                service.getAllLeads(pageable)
            )
        );
    }

    // =========================================
    // 4. GET UNASSIGNED LEADS
    // =========================================

    @GetMapping("/unassigned")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public ResponseEntity<ApiResponse<Page<LeadModel>>> unassigned(@PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {

        return ResponseEntity.ok(
            ApiResponse.success(
                "Unassigned leads fetched successfully",
                service.getUnassignedLeads(pageable)
            )
        );
    }

    // =========================================
    // 5. GET LEADS BY COUNSELLOR
    // =========================================

    @GetMapping("/counsellor/{counsellorId}")
    @PreAuthorize(
        "hasAnyRole('SUPER_ADMIN','ADMIN') or " +
        "(hasAuthority('LEAD_VIEW') and " +
        "@accessService.canAccessCounsellor(#p0))"
    )
    public ResponseEntity<ApiResponse<Page<LeadModel>>> byCounsellor(
            @PathVariable Long counsellorId,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {

        return ResponseEntity.ok(
            ApiResponse.success(
                "User leads fetched successfully",
                service.getLeadsByCounsellor(counsellorId, pageable)
            )
        );
    }

    // =========================================
    // 6. GET LEAD BY ID
    // =========================================

    @GetMapping("/{id}")
    @PreAuthorize(
        "hasAnyRole('SUPER_ADMIN','ADMIN') or " +
        "(hasAuthority('LEAD_VIEW') and " +
        "@accessService.canAccessLead(#p0))"
    )
    public ResponseEntity<ApiResponse<LeadModel>> getById(
            @PathVariable Long id) {

        return ResponseEntity.ok(
            ApiResponse.success(
                "Lead fetched successfully",
                service.getLeadById(id)
            )
        );
    }

    // =========================================
    // 7. UPDATE LEAD
    // =========================================


@PutMapping("/{id}")
@PreAuthorize(
    "hasAnyRole('SUPER_ADMIN','ADMIN') or " +
    "(hasRole('COUNSELLOR') and " +
    "hasAuthority('LEAD_UPDATE') and " +
    "@accessService.canAccessLead(#p0))"
)
public ResponseEntity<ApiResponse<LeadModel>> update(
        @PathVariable Long id,
        @RequestBody LeadModel model) {

    LeadModel updated = service.updateLead(id, model);

    return ResponseEntity.ok(
        ApiResponse.success(
            "Lead updated successfully",
            updated
        )
    );
}


    // =========================================
    // 8. REASSIGN LEAD
    // =========================================

    @PutMapping("/{id}/reassign/{counsellorId}")
    @PreAuthorize(CAN_TRANSFER_LEADS)
    public ResponseEntity<ApiResponse<LeadModel>> reassign(
            @PathVariable Long id,
            @PathVariable Long counsellorId) {

        return ResponseEntity.ok(
            ApiResponse.success(
                "Lead reassigned successfully",
                service.reassignLead(id, counsellorId)
            )
        );
    }

    @PutMapping("/transfer")
    @PreAuthorize(CAN_TRANSFER_LEADS)
    public ApiResponse<List<LeadModel>> transferSelected(@RequestBody SelectedTransfer request) {
        return ApiResponse.success("Leads transferred successfully",
            service.transferSelectedLeads(request.leadIds(), request.counsellorId()));
    }

    @GetMapping("/transfer-destinations")
    @PreAuthorize(CAN_TRANSFER_LEADS)
    public ApiResponse<List<LeadService.TransferDestination>> transferDestinations() {
        return ApiResponse.success("Transfer destinations fetched successfully", service.getTransferDestinations());
    }

    public record SelectedTransfer(List<Long> leadIds, Long counsellorId) {}

    // =========================================
    // 9. DELETE LEAD
    // =========================================

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public ResponseEntity<ApiResponse<Void>> delete(
            @PathVariable Long id) {

        service.deleteLead(id);

        return ResponseEntity.ok(
            ApiResponse.<Void>success(
                "Lead deleted successfully",
                null
            )
        );
    }






// Request model
public record BulkTransferRequest(
        Long fromCounsellorId,
        List<Long> toCounsellorIds
) {}

// Bulk transfer API
@PutMapping("/bulk-transfer")
@PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
public ResponseEntity<ApiResponse<Map<String, Object>>>
        bulkTransfer(
            @RequestBody BulkTransferRequest request) {

    if (request == null) {
        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Request body is required"
        );
    }

    Map<String, Object> result =
        service.bulkTransferLeads(
            request.fromCounsellorId(),
            request.toCounsellorIds()
        );

    return ResponseEntity.ok(
        ApiResponse.success(
            "All assigned leads transferred successfully",
            result
        )
    );
}

}
