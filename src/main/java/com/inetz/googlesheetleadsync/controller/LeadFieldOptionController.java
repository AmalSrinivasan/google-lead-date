package com.inetz.googlesheetleadsync.controller;

import com.inetz.googlesheetleadsync.entity.LeadFieldOption;
import com.inetz.googlesheetleadsync.model.ApiResponse;
import com.inetz.googlesheetleadsync.serviceimpl.LeadFieldOptionService;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/lead-field-options")
public class LeadFieldOptionController {
    private final LeadFieldOptionService service;
    public LeadFieldOptionController(LeadFieldOptionService service) { this.service = service; }
    public record ChoiceRequest(String value, Integer displayOrder, Boolean active) {}
    @GetMapping("/fields")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','COUNSELLOR')")
    public ApiResponse<Set<String>> fields() { return ApiResponse.success("Available fields", service.fields()); }
    @GetMapping("/{field}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','COUNSELLOR')")
    public ApiResponse<List<LeadFieldOption>> list(@PathVariable String field) { return ApiResponse.success("Active choices", service.list(field, false)); }
    @GetMapping("/{field}/all")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<List<LeadFieldOption>> all(@PathVariable String field) { return ApiResponse.success("All choices", service.list(field, true)); }
    @PostMapping("/{field}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<LeadFieldOption>> add(@PathVariable String field, @RequestBody ChoiceRequest body) {
        if (body == null) throw new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST, "Body required");
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success("Choice added", service.add(field, body.value(), body.displayOrder() == null ? 0 : body.displayOrder())));
    }
    @PatchMapping("/{id}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<LeadFieldOption> update(@PathVariable Long id, @RequestBody ChoiceRequest body) {
        if (body == null) throw new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST, "Body required");
        return ApiResponse.success("Choice updated", service.update(id, body.value(), body.displayOrder(), body.active()));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        service.deactivate(id);
        return ResponseEntity.noContent().build();
    }
}
