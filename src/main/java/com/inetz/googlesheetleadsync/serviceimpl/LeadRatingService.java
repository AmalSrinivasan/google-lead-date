package com.inetz.googlesheetleadsync.serviceimpl;

import com.inetz.googlesheetleadsync.ai.GroqToolCallingService;
import com.inetz.googlesheetleadsync.entity.Lead;
import com.inetz.googlesheetleadsync.entity.LeadFollowUp;
import com.inetz.googlesheetleadsync.entity.Role;
import com.inetz.googlesheetleadsync.entity.User;
import com.inetz.googlesheetleadsync.repository.LeadFollowUpRepository;
import com.inetz.googlesheetleadsync.repository.LeadRepository;
import com.inetz.googlesheetleadsync.security.AccessService;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Collections;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.event.TransactionPhase;
import java.util.concurrent.CompletableFuture;

@Service
public class LeadRatingService {

    private static final Logger log = LoggerFactory.getLogger(LeadRatingService.class);
    public record RemarksChanged(Long leadId) {}

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onRemarksChanged(RemarksChanged event) {
        CompletableFuture.runAsync(() -> {
            try { rateInternal(event.leadId(), false); }
            catch (Exception ex) { log.warn("Automatic rating failed for lead {}", event.leadId(), ex); }
        });
    }

    private final LeadRepository leads;
    private final LeadFollowUpRepository followUps;
    private final AccessService access;
    private final GroqToolCallingService ai;
    private final TransactionTemplate transactions;

    public LeadRatingService(LeadRepository leads, LeadFollowUpRepository followUps, AccessService access,
            GroqToolCallingService ai, PlatformTransactionManager manager) {
        this.leads = leads;
        this.followUps = followUps;
        this.access = access;
        this.ai = ai;
        this.transactions = new TransactionTemplate(manager);
    }

    public Result rate(Long leadId) {
        return rateInternal(leadId, true);
    }

    private Result rateInternal(Long leadId, boolean enforceAccess) {
        List<Remark> snapshot = transactions.execute(tx -> {
            Lead lead = leads.findById(leadId).orElse(null);
            if (enforceAccess) checkAccess(lead);
            return lead == null ? List.of() : allRemarks(leadId);
        });
        if (snapshot == null || snapshot.isEmpty()) {
            if (enforceAccess) throw new ResponseStatusException(HttpStatus.UNPROCESSABLE_ENTITY, "Follow-up remarks are required to rate this lead");
            transactions.executeWithoutResult(tx -> { Lead lead = leads.lockById(leadId).orElse(null); if (lead != null && allRemarks(leadId).isEmpty()) lead.setAiRating(null); });
            return null;
        }

        GroqToolCallingService.FollowUpRating rating;
        try {
            rating = ai.rateFollowUp(snapshot.stream().map(r -> "Follow-up " + r.id() + ": " + r.text()).collect(java.util.stream.Collectors.joining("\n")));
        } catch (RuntimeException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "AI could not rate the follow-up", exception);
        }

        return transactions.execute(tx -> {
            Lead lead = leads.lockById(leadId).orElse(null);
            if (enforceAccess) checkAccess(lead);
            if (lead == null) return null;
            if (!snapshot.equals(allRemarks(leadId))) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Follow-up remarks changed. Request a new rating.");
            }
            lead.setAiRating(rating.rating());
            return new Result(leadId, snapshot.get(snapshot.size() - 1).id(), rating.rating(), rating.reason());
        });
    }

    private List<Remark> allRemarks(Long leadId) {
        List<LeadFollowUp> rows = followUps.findByLead_IdOrderByCreatedAtDesc(leadId);
        List<Remark> remarks = new java.util.ArrayList<>(rows.stream()
            .filter(f -> f.getRemarks() != null && !f.getRemarks().isBlank())
            .map(f -> new Remark(f.getId(), f.getRemarks())).toList());
        Collections.reverse(remarks);
        return remarks;
    }

    private void checkAccess(Lead lead) {
        User actor = access.currentUser();
        if (actor.getRole() == Role.COUNSELLOR && (lead == null || lead.getAssignedCounsellor() == null
                || !actor.getId().equals(lead.getAssignedCounsellor().getId()))) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You can rate only your assigned leads");
        }
        if (lead == null) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Lead not found");
        }
    }

    private record Remark(Long id, String text) {}

    public record Result(Long leadId, Long followUpId, BigDecimal aiRating, String reason) {}
}
