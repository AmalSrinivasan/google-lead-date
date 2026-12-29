
package com.inetz.googlesheetleadsync.serviceimpl;

import com.inetz.googlesheetleadsync.entity.*;
import com.inetz.googlesheetleadsync.model.LeadFollowUpModel;
import com.inetz.googlesheetleadsync.repository.*;
import com.inetz.googlesheetleadsync.security.AccessService;
import com.inetz.googlesheetleadsync.service.LeadFollowUpService;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Locale;

import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LeadFollowUpServiceImpl
        implements LeadFollowUpService {

    private final LeadFollowUpRepository repository;
    private final LeadRepository leadRepository;
    private final UserRepository counsellorRepository;
    private final AccessService accessService;
    @org.springframework.beans.factory.annotation.Autowired
    private LeadActivityService leadActivity;
    @org.springframework.beans.factory.annotation.Autowired
    private org.springframework.context.ApplicationEventPublisher events;
    private final LeadFieldOptionService fieldOptions;

    public LeadFollowUpServiceImpl(
            LeadFollowUpRepository repository,
            LeadRepository leadRepository,
            UserRepository counsellorRepository,
            AccessService accessService, LeadFieldOptionService fieldOptions) {

        this.repository = repository;
        this.leadRepository = leadRepository;
        this.counsellorRepository = counsellorRepository;
        this.accessService = accessService;
        this.fieldOptions = fieldOptions;
    }

    // ========================================
    // COMMON METHODS
    // ========================================

    private LeadFollowUp find(Long id) {

        return repository.findById(id).orElseThrow(() ->
            new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Follow-up not found"
            )
        );
    }

    private User findCounsellor(Long id) {

        return counsellorRepository.findByIdAndRole(id, Role.COUNSELLOR)
            .orElseThrow(() ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "User not found"
                )
            );
    }

    private LeadFollowUpModel toModel(LeadFollowUp f) {

        LeadFollowUpModel m = new LeadFollowUpModel();

        m.setId(f.getId());

        m.setLeadId(f.getLead().getId());

        m.setAssignedTo(
            f.getAssignedTo().getId()
        );

        m.setType(f.getType());
        m.setScheduledAt(f.getScheduledAt());
        m.setStatus(f.getStatus());
        m.setRemarks(f.getRemarks());

        m.setLeadStageAtTime(
            f.getLeadStageAtTime()
        );

        m.setCreatedAt(f.getCreatedAt());
        m.setUpdatedAt(f.getUpdatedAt());
        m.setCompletedAt(f.getCompletedAt());

        m.setCompletedBy(
            f.getCompletedBy() == null
                ? null
                : f.getCompletedBy().getId()
        );

        m.setOutcome(f.getOutcome());

        return m;
    }

    // ========================================
    // 1. CREATE FOLLOW-UP
    // ========================================

    @Override
    @Transactional
    public LeadFollowUpModel create(
            LeadFollowUpModel m) {

        if (m.getLeadId() == null) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "leadId required"
            );
        }

        User actor = accessService.currentUser();
        Lead lead = leadRepository.lockById(m.getLeadId()).orElse(null);
        User assignee = lead == null ? null : lead.getAssignedCounsellor();

        if (actor.getRole() == Role.COUNSELLOR &&
                (assignee == null || !actor.getId().equals(assignee.getId()))) {
            throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "You can create follow-ups only for leads assigned to you"
            );
        }

        if (lead == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Lead not found");
        }

        if (assignee == null) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Assign a counsellor before creating follow-up"
            );
        }

        if (m.getType() == null ||
                m.getType().isBlank()) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "type required"
            );
        }

        LeadFollowUp f = new LeadFollowUp();

        f.setLead(lead);

        // Always use the lead's assigned counsellor.
        f.setAssignedTo(assignee);

        f.setType(m.getType());
        f.setScheduledAt(m.getScheduledAt());
        fieldOptions.validate("status", "PENDING", null);
        f.setStatus("PENDING");
        f.setRemarks(m.getRemarks());
        f.setLeadStageAtTime(lead.getLeadStage());

        LeadFollowUp saved = repository.saveAndFlush(f);
        if (events != null && saved.getRemarks() != null && !saved.getRemarks().isBlank())
            events.publishEvent(new LeadRatingService.RemarksChanged(lead.getId()));
        return toModel(saved);
    }

    // ========================================
    // 2. GET ALL FOLLOW-UPS
    // ========================================

    @Override
    @Transactional(readOnly = true)
    public List<LeadFollowUpModel> getAll() {

        return repository.findAll()
            .stream()
            .map(this::toModel)
            .toList();
    }

    // ========================================
    // 3. GET FOLLOW-UP BY ID
    // ========================================

    @Override
    @Transactional(readOnly = true)
    public LeadFollowUpModel getById(Long id) {

        return toModel(find(id));
    }

    // ========================================
    // 4. GET FOLLOW-UPS BY LEAD
    // ========================================

    @Override
    @Transactional(readOnly = true)
    public List<LeadFollowUpModel> getByLead(
            Long leadId) {

        return repository
            .findByLead_IdOrderByCreatedAtDesc(leadId)
            .stream()
            .map(this::toModel)
            .toList();
    }

    // ========================================
    // 5. GET FOLLOW-UPS BY COUNSELLOR
    // ========================================

    @Override
    @Transactional(readOnly = true)
    public List<LeadFollowUpModel> getByCounsellor(
            Long counsellorId) {

        return repository
            .findByAssignedTo_IdOrderByScheduledAtAsc(
                counsellorId
            )
            .stream()
            .map(this::toModel)
            .toList();
    }

    // ========================================
    // 6. UPDATE FOLLOW-UP
    // ========================================

    @Override
    @Transactional
    public LeadFollowUpModel update(
            Long id,
            LeadFollowUpModel m) {

        User actor = accessService.currentUser();
        Lead lockedLead = repository.findLeadIdByFollowUpId(id)
            .flatMap(leadRepository::lockById).orElse(null);
        if (actor.getRole() == Role.COUNSELLOR) {
            Lead lead = lockedLead;
            if (lead == null || lead.getAssignedCounsellor() == null ||
                    !actor.getId().equals(lead.getAssignedCounsellor().getId())) {
                throw followUpUpdateDenied();
            }
        }

        LeadFollowUp f = repository.lockById(id).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Follow-up not found")
        );
        if (actor.getRole() == Role.COUNSELLOR &&
                (f.getAssignedTo() == null || !actor.getId().equals(f.getAssignedTo().getId()))) {
            throw followUpUpdateDenied();
        }

        if (m.getStatus() != null) {

            String requested = m.getStatus()
                .trim()
                .toUpperCase(Locale.ROOT);


            if (!"PENDING".equalsIgnoreCase(f.getStatus())
                    && !f.getStatus().equalsIgnoreCase(requested)) {

                throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Completed or cancelled follow-up cannot be reopened"
                );
            }

            fieldOptions.validate("status", requested, f.getStatus());
            f.setStatus(requested);

            if (requested.equals("COMPLETED")
                    && f.getCompletedAt() == null) {

                if (m.getCompletedBy() == null) {

                    throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "completedBy required"
                    );
                }

                User performer =
                    findCounsellor(m.getCompletedBy());

                if (!performer.getId().equals(
                        f.getAssignedTo().getId())) {

                    throw new ResponseStatusException(
                        HttpStatus.BAD_REQUEST,
                        "completedBy must match assigned counsellor"
                    );
                }

                f.setCompletedAt(
                    LocalDateTime.now(
                        ZoneId.of("Asia/Kolkata")
                    )
                );

                f.setCompletedBy(performer);
            }
        }

        if (m.getType() != null) {
            f.setType(m.getType());
        }

        if (m.getScheduledAt() != null) {
            f.setScheduledAt(m.getScheduledAt());
        }

        if (m.getRemarks() != null) {
            f.setRemarks(m.getRemarks());
        }

        if (m.getOutcome() != null) {
            f.setOutcome(m.getOutcome());
        }

        if (m.getLeadStageAtTime() != null) {
            fieldOptions.validate("leadStageAtTime", m.getLeadStageAtTime(), f.getLeadStageAtTime());
            f.setLeadStageAtTime(m.getLeadStageAtTime());
        }

        // Keep assignedTo unchanged.

        LeadFollowUp saved = repository.saveAndFlush(f);
        if (leadActivity != null && "COMPLETED".equalsIgnoreCase(saved.getStatus()))
            leadActivity.recalculate(saved.getLead().getId());
        if (events != null && m.getRemarks() != null)
            events.publishEvent(new LeadRatingService.RemarksChanged(saved.getLead().getId()));
        return toModel(saved);
    }

    private ResponseStatusException followUpUpdateDenied() {
        return new ResponseStatusException(
            HttpStatus.FORBIDDEN, "You can update only follow-ups assigned to you on your leads"
        );
    }

    // ========================================
    // 7. DELETE FOLLOW-UP
    // ========================================

    @Override
    @Transactional
    public void delete(Long id) {

        LeadFollowUp f = find(id);

        if ("COMPLETED".equalsIgnoreCase(
                f.getStatus())) {

            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Completed follow-up history cannot be deleted"
            );
        }

        Long leadId = f.getLead().getId();
        boolean hasRemarks = f.getRemarks() != null && !f.getRemarks().isBlank();
        repository.delete(f);
        if (events != null && hasRemarks) events.publishEvent(new LeadRatingService.RemarksChanged(leadId));
    }

    // ========================================
    // 8. AUTOMATIC TODAY'S FOLLOW-UPS
    // ADMIN / SUPER_ADMIN / COUNSELLOR
    // ========================================

    @Override
    @Transactional(readOnly = true)
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','COUNSELLOR')")
    public List<LeadFollowUpModel> getTodayScheduledFollowUps() {
        return getTodayScheduledFollowUps(Pageable.unpaged()).getContent();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<LeadFollowUpModel> getAll(Pageable pageable) {
        return repository.findAll(pageable).map(this::toModel);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<LeadFollowUpModel> getFilteredFollowUps(String filter, Pageable pageable) {
        User actor = accessService.currentUser();
        Long ownerId = actor.getRole() == Role.COUNSELLOR ? actor.getId() : null;
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Kolkata"));
        Page<LeadFollowUp> matches = switch (filter) {
            case "overdue" -> repository.findForTab("PENDING", ownerId, today.atStartOfDay(), null, pageable);
            case "upcoming" -> repository.findForTab("PENDING", ownerId, null, today.plusDays(1).atStartOfDay(), pageable);
            case "completed" -> repository.findForTab("COMPLETED", ownerId, null, null, pageable);
            default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown follow-up filter");
        };
        return matches.map(this::toModel);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<LeadFollowUpModel> getByLead(Long leadId, Pageable pageable) {
        return repository.findByLead_IdOrderByCreatedAtDesc(leadId, pageable).map(this::toModel);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<LeadFollowUpModel> getByCounsellor(Long counsellorId, Pageable pageable) {
        return repository.findByAssignedTo_IdOrderByScheduledAtAsc(counsellorId, pageable).map(this::toModel);
    }
    @Override
    @Transactional(readOnly = true)
    @PreAuthorize(
        "hasAnyRole('SUPER_ADMIN','ADMIN','COUNSELLOR')"
    )
    public Page<LeadFollowUpModel>
            getTodayScheduledFollowUps(Pageable pageable) {

        // Automatically calculate today's date
        // using Indian Standard Time.
        LocalDate today = LocalDate.now(
            ZoneId.of("Asia/Kolkata")
        );

        LocalDateTime start =
            today.atStartOfDay();

        LocalDateTime end =
            today.plusDays(1).atStartOfDay();

        Authentication authentication =
            SecurityContextHolder.getContext()
                .getAuthentication();

        if (authentication == null) {

            throw new ResponseStatusException(
                HttpStatus.UNAUTHORIZED,
                "Authentication required"
            );
        }

        boolean isAdmin = authentication
            .getAuthorities()
            .stream()
            .anyMatch(authority ->
                authority.getAuthority()
                    .equals("ROLE_ADMIN")
                ||
                authority.getAuthority()
                    .equals("ROLE_SUPER_ADMIN")
            );

        Page<LeadFollowUp> followUps;

        if (isAdmin) {

            // SUPER_ADMIN / ADMIN
            // Get all pending follow-ups due today.
            followUps = repository
                .findByScheduledAtGreaterThanEqualAndScheduledAtLessThanAndStatusIgnoreCaseOrderByScheduledAtAsc(
                    start,
                    end,
                    "PENDING", pageable
                );

        } else {

            // COUNSELLOR
            // Get only their own assigned follow-ups.
            User user = accessService.currentUser();

            if (user.getRole() != com.inetz.googlesheetleadsync.entity.Role.COUNSELLOR) {

                throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "User account is not linked"
                );
            }

            Long counsellorId =
                user.getId();

            followUps = repository
                .findByScheduledAtGreaterThanEqualAndScheduledAtLessThanAndStatusIgnoreCaseAndAssignedTo_IdOrderByScheduledAtAsc(
                    start,
                    end,
                    "PENDING",
                    counsellorId, pageable
                );
        }

        return followUps.map(this::toModel);
    }
}
