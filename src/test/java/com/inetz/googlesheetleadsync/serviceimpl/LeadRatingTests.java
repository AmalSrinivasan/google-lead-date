package com.inetz.googlesheetleadsync.serviceimpl;

import com.inetz.googlesheetleadsync.ai.GroqToolCallingService;
import com.inetz.googlesheetleadsync.entity.Lead;
import com.inetz.googlesheetleadsync.entity.LeadFollowUp;
import com.inetz.googlesheetleadsync.entity.Role;
import com.inetz.googlesheetleadsync.entity.User;
import com.inetz.googlesheetleadsync.repository.LeadFollowUpRepository;
import com.inetz.googlesheetleadsync.repository.LeadRepository;
import com.inetz.googlesheetleadsync.security.AccessService;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class LeadRatingTests {

    @Test
    void aNewRemarkReplacesTheScoreAndAStaleResultIsRejected() {
        var leads = mock(LeadRepository.class);
        var followUps = mock(LeadFollowUpRepository.class);
        var access = mock(AccessService.class);
        var ai = mock(GroqToolCallingService.class);
        var manager = mock(PlatformTransactionManager.class);
        when(manager.getTransaction(any())).thenAnswer(call -> new SimpleTransactionStatus());

        var owner = User.builder().id(3L).role(Role.COUNSELLOR).build();
        var lead = new Lead();
        lead.setAssignedCounsellor(owner);
        when(access.currentUser()).thenReturn(owner);
        when(leads.findById(5L)).thenReturn(Optional.of(lead));
        when(leads.lockById(5L)).thenReturn(Optional.of(lead));

        var first = new LeadFollowUp();
        first.setId(11L);
        first.setRemarks("Ready to enrol today");
        var second = new LeadFollowUp();
        second.setId(12L);
        second.setRemarks("No longer interested");
        when(followUps.lockById(11L)).thenReturn(Optional.of(first));
        when(followUps.lockById(12L)).thenReturn(Optional.of(second));
        when(followUps.findByLead_IdOrderByCreatedAtDesc(5L)).thenReturn(
            List.of(first), List.of(first), List.of(second, first), List.of(second, first), List.of(first), List.of(second, first)
        );
        when(ai.rateFollowUp("Follow-up 11: Ready to enrol today")).thenReturn(
            new GroqToolCallingService.FollowUpRating(new BigDecimal("9.0"), "Ready to enrol")
        );
        when(ai.rateFollowUp("Follow-up 11: Ready to enrol today\nFollow-up 12: No longer interested")).thenReturn(
            new GroqToolCallingService.FollowUpRating(new BigDecimal("4.0"), "Interest has dropped")
        );

        var service = new LeadRatingService(leads, followUps, access, ai, manager);
        assertEquals(new BigDecimal("9.0"), service.rate(5L).aiRating());
        assertEquals(new BigDecimal("4.0"), service.rate(5L).aiRating());
        var stale = assertThrows(ResponseStatusException.class, () -> service.rate(5L));
        assertEquals(HttpStatus.CONFLICT, stale.getStatusCode());
        assertEquals(new BigDecimal("4.0"), lead.getAiRating());
    }
}
