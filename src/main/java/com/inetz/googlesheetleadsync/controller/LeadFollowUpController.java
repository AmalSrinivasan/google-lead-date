
package com.inetz.googlesheetleadsync.controller;

import java.net.URI;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.domain.Sort;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import com.inetz.googlesheetleadsync.model.ApiResponse;
import com.inetz.googlesheetleadsync.model.LeadFollowUpModel;
import com.inetz.googlesheetleadsync.service.LeadFollowUpService;

@RestController
@RequestMapping("/api/follow-ups")
public class LeadFollowUpController {

    private static final String CAN_VIEW_FOLLOW_UPS =
        "hasAnyRole('SUPER_ADMIN','ADMIN') or " +
        "(hasRole('COUNSELLOR') and hasAuthority('FOLLOWUP_VIEW'))";

    private final LeadFollowUpService service;

    public LeadFollowUpController(
            LeadFollowUpService service) {
        this.service = service;
    }

    // CREATE
    @PostMapping
    @PreAuthorize(
        "hasAnyRole('SUPER_ADMIN','ADMIN') or " +
        "(hasRole('COUNSELLOR') and hasAuthority('FOLLOWUP_CREATE'))"
    )
    public ResponseEntity<ApiResponse<LeadFollowUpModel>>
            create(@RequestBody LeadFollowUpModel model) {

        LeadFollowUpModel saved = service.create(model);

        return ResponseEntity
            .created(URI.create(
                "/api/follow-ups/" + saved.getId()
            ))
            .body(ApiResponse.success(
                "Follow-up created successfully",
                saved
            ));
    }

    // GET ALL
    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public ResponseEntity<ApiResponse<Page<LeadFollowUpModel>>>
            getAll(@PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {

        return ResponseEntity.ok(
            ApiResponse.success(
                "Follow-ups fetched successfully",
                service.getAll(pageable)
            )
        );
    }

    // TODAY'S SCHEDULED FOLLOW-UPS
    // Keep this before /{id} for clarity.
    @GetMapping("/due-today")
    @PreAuthorize(
        "hasAnyRole('SUPER_ADMIN','ADMIN','COUNSELLOR')"
    )
    public ResponseEntity<ApiResponse<Page<LeadFollowUpModel>>>
            getTodayScheduledFollowUps(@PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {

        return ResponseEntity.ok(
            ApiResponse.success(
                "Today's follow-ups fetched successfully",
                service.getTodayScheduledFollowUps(pageable)
            )
        );
    }

    @GetMapping("/overdue")
    @PreAuthorize(CAN_VIEW_FOLLOW_UPS)
    public ApiResponse<Page<LeadFollowUpModel>> overdue(
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return ApiResponse.success("Overdue follow-ups fetched successfully", service.getFilteredFollowUps("overdue", pageable));
    }

    @GetMapping("/upcoming")
    @PreAuthorize(CAN_VIEW_FOLLOW_UPS)
    public ApiResponse<Page<LeadFollowUpModel>> upcoming(
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return ApiResponse.success("Upcoming follow-ups fetched successfully", service.getFilteredFollowUps("upcoming", pageable));
    }

    @GetMapping("/completed")
    @PreAuthorize(CAN_VIEW_FOLLOW_UPS)
    public ApiResponse<Page<LeadFollowUpModel>> completed(
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {
        return ApiResponse.success("Completed follow-ups fetched successfully", service.getFilteredFollowUps("completed", pageable));
    }

    // FOLLOW-UPS BY LEAD
    @GetMapping("/lead/{leadId}")
    @PreAuthorize(
        "hasAnyRole('SUPER_ADMIN','ADMIN') or " +
        "(hasRole('COUNSELLOR') and " +
        "hasAuthority('FOLLOWUP_VIEW') and " +
        "@accessService.canAccessLead(#p0))"
    )
    public ResponseEntity<ApiResponse<Page<LeadFollowUpModel>>>
            getByLead(@PathVariable Long leadId,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {

        return ResponseEntity.ok(
            ApiResponse.success(
                "Lead follow-ups fetched successfully",
                service.getByLead(leadId, pageable)
            )
        );
    }

    // FOLLOW-UPS BY COUNSELLOR
    @GetMapping("/counsellor/{counsellorId}")
    @PreAuthorize(
        "hasAnyRole('SUPER_ADMIN','ADMIN') or " +
        "(hasRole('COUNSELLOR') and " +
        "hasAuthority('FOLLOWUP_VIEW') and " +
        "@accessService.canAccessCounsellor(#p0))"
    )
    public ResponseEntity<ApiResponse<Page<LeadFollowUpModel>>>
            getByCounsellor(@PathVariable Long counsellorId,
            @PageableDefault(size = 20, sort = "id", direction = Sort.Direction.DESC) Pageable pageable) {

        return ResponseEntity.ok(
            ApiResponse.success(
                "User follow-ups fetched successfully",
                service.getByCounsellor(counsellorId, pageable)
            )
        );
    }

    // GET BY ID
    @GetMapping("/{id}")
    @PreAuthorize(
        "hasAnyRole('SUPER_ADMIN','ADMIN') or " +
        "(hasRole('COUNSELLOR') and " +
        "hasAuthority('FOLLOWUP_VIEW') and " +
        "@accessService.canAccessFollowUp(#p0))"
    )
    public ResponseEntity<ApiResponse<LeadFollowUpModel>>
            getById(@PathVariable Long id) {

        return ResponseEntity.ok(
            ApiResponse.success(
                "Follow-up fetched successfully",
                service.getById(id)
            )
        );
    }

    // UPDATE
    @PutMapping("/{id}")
    @PreAuthorize(
        "hasAnyRole('SUPER_ADMIN','ADMIN') or " +
        "(hasRole('COUNSELLOR') and hasAuthority('FOLLOWUP_UPDATE'))"
    )
    public ResponseEntity<ApiResponse<LeadFollowUpModel>>
            update(
                @PathVariable Long id,
                @RequestBody LeadFollowUpModel model) {

        return ResponseEntity.ok(
            ApiResponse.success(
                "Follow-up updated successfully",
                service.update(id, model)
            )
        );
    }

    // DELETE
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public ResponseEntity<ApiResponse<Void>>
            delete(@PathVariable Long id) {

        service.delete(id);

        return ResponseEntity.ok(
            ApiResponse.<Void>success(
                "Follow-up deleted successfully",
                null
            )
        );
    }
}
