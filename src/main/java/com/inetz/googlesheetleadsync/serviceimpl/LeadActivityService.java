package com.inetz.googlesheetleadsync.serviceimpl;

import com.inetz.googlesheetleadsync.entity.Lead;
import com.inetz.googlesheetleadsync.entity.LeadFollowUp;
import com.inetz.googlesheetleadsync.repository.LeadFollowUpRepository;
import com.inetz.googlesheetleadsync.repository.LeadRepository;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LeadActivityService {
    private static final ZoneId ZONE = ZoneId.of("Asia/Kolkata");
    private static final Set<String> FAILED = Set.of("RNR", "CUT CALL", "CALL CUT", "NOT ANSWERED", "NO ANSWER");
    private static final Set<String> TERMINAL = Set.of("NOT INTERESTED", "NOTINTERESTED", "JOINED SOMEWHERE", "JOIN SOMEWHERE", "JOINSOMEWHERE", "BLOCKED");
    private static final Set<String> ANSWERED = Set.of("ANSWERED", "ATTENDED", "ATTEND", "ATTEN", "CONNECTED", "INTERESTED");
    private final LeadRepository leads;
    private final LeadFollowUpRepository followUps;

    public LeadActivityService(LeadRepository leads, LeadFollowUpRepository followUps) {
        this.leads = leads;
        this.followUps = followUps;
    }

    @Transactional
    public void recalculate(Long leadId) {
        Lead lead = leads.lockById(leadId).orElse(null);
        if (lead == null) return;
        String status = evaluate(followUps.findCompletedForActivity(leadId), LocalDateTime.now(ZONE));
        if (status != null && !status.equals(lead.getActivityStatus())) lead.setActivityStatus(status);
    }

    // A null result means the available history does not establish a state.
    static String evaluate(List<LeadFollowUp> history, LocalDateTime now) {
        LocalDateTime failureSince = null;
        String status = null;
        for (LeadFollowUp followUp : history) {
            if (followUp.getCompletedAt() == null || followUp.getCompletedAt().isAfter(now)) continue;
            Signal signal = classify(followUp);
            switch (signal) {
                case TERMINAL -> { status = "INACTIVE"; failureSince = null; }
                case ANSWERED -> { status = "ACTIVE"; failureSince = null; }
                case FAILED -> {
                    if (failureSince == null) failureSince = followUp.getCompletedAt();
                    // A terminal outcome stays inactive until an answered follow-up.
                    if (!"INACTIVE".equals(status)) status = "ACTIVE";
                }
                case UNKNOWN -> { failureSince = null; }
            }
        }
        if (failureSince != null && !now.isBefore(failureSince.plusDays(15))) return "INACTIVE";
        return status;
    }

    private enum Signal { TERMINAL, ANSWERED, FAILED, UNKNOWN }

    private static Signal classify(LeadFollowUp followUp) {
        List<String> values = java.util.stream.Stream.of(followUp.getOutcome(), followUp.getLeadStageAtTime(), followUp.getRemarks())
            .filter(java.util.Objects::nonNull).map(LeadActivityService::normalize).toList();
        if (values.stream().anyMatch(TERMINAL::contains)) return Signal.TERMINAL;
        boolean answered = values.stream().anyMatch(ANSWERED::contains);
        boolean failed = values.stream().anyMatch(FAILED::contains);
        if (answered && failed) return Signal.UNKNOWN;
        if (answered) return Signal.ANSWERED;
        if (failed) return Signal.FAILED;
        return Signal.UNKNOWN;
    }

    private static String normalize(String value) {
        return value.strip().toUpperCase(Locale.ROOT).replaceAll("[_\\-]+", " ").replaceAll("\\s+", " ");
    }
}
