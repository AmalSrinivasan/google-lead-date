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

@Service
public class LeadRatingService {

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
        Remark snapshot = transactions.execute(tx -> {
            checkAccess(leads.findById(leadId).orElse(null));
            return latestRemark(leadId);
        });

        GroqToolCallingService.FollowUpRating rating;
        try {
            rating = ai.rateFollowUp(snapshot.text());
        } catch (RuntimeException exception) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "AI could not rate the follow-up", exception);
        }

        return transactions.execute(tx -> {
            Lead lead = leads.lockById(leadId).orElse(null);
            checkAccess(lead);
            Remark latest = latestRemark(leadId);
            LeadFollowUp source = followUps.lockById(snapshot.id()).orElse(null);
            if (!snapshot.equals(latest) || source == null || !snapshot.text().equals(source.getRemarks())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Follow-up remarks changed. Request a new rating.");
            }
            lead.setAiRating(rating.rating());
            return new Result(leadId, snapshot.id(), rating.rating(), rating.reason());
        });
    }

    private Remark latestRemark(Long leadId) {
        return followUps.findLatestWithRemarks(leadId, PageRequest.of(0, 1)).stream()
            .findFirst()
            .map(followUp -> new Remark(followUp.getId(), followUp.getRemarks()))
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.UNPROCESSABLE_ENTITY, "Follow-up remarks are required to rate this lead"
            ));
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
