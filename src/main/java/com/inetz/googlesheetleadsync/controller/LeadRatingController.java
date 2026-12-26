package com.inetz.googlesheetleadsync.controller;

import com.inetz.googlesheetleadsync.model.ApiResponse;
import com.inetz.googlesheetleadsync.model.LeadModel;
import com.inetz.googlesheetleadsync.service.LeadService;
import com.inetz.googlesheetleadsync.serviceimpl.LeadRatingService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RequestParam;
import java.math.BigDecimal;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

@RestController
@RequestMapping("/api/leads")
public class LeadRatingController {

    private final LeadRatingService ratings;
    private final LeadService leads;

    public LeadRatingController(LeadRatingService ratings, LeadService leads) {
        this.ratings = ratings;
        this.leads = leads;
    }

    @PostMapping("/{id}/ai-rating")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN') or (hasRole('COUNSELLOR') and hasAuthority('LEAD_UPDATE'))")
    public ApiResponse<LeadRatingService.Result> rate(@PathVariable Long id) {
        return ApiResponse.success("Lead rating saved", ratings.rate(id));
    }

    @GetMapping("/high-priority")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN') or (hasRole('COUNSELLOR') and hasAuthority('LEAD_VIEW'))")
    public ApiResponse<Page<LeadModel>> highPriority(@RequestParam(required = false) BigDecimal minRating, @PageableDefault(size = 20) Pageable pageable) {
        if (minRating != null && (minRating.signum() < 0 || minRating.compareTo(BigDecimal.TEN) > 0))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "minRating must be between 0 and 10");
        Pageable page = PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
        return ApiResponse.success("Rated leads retrieved", minRating == null
            ? leads.getHighPriorityLeads(page) : leads.getLeadsByMinimumRating(minRating, page));
    }
}
