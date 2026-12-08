package com.inetz.googlesheetleadsync;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;

import java.util.Optional;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import com.inetz.googlesheetleadsync.entity.Lead;
import com.inetz.googlesheetleadsync.entity.LeadFollowUp;
import com.inetz.googlesheetleadsync.entity.Role;
import com.inetz.googlesheetleadsync.entity.User;
import com.inetz.googlesheetleadsync.model.LeadFollowUpModel;
import com.inetz.googlesheetleadsync.model.LeadModel;
import com.inetz.googlesheetleadsync.repository.LeadFollowUpRepository;
import com.inetz.googlesheetleadsync.repository.LeadRepository;
import com.inetz.googlesheetleadsync.repository.UserRepository;
import com.inetz.googlesheetleadsync.security.AccessService;
import com.inetz.googlesheetleadsync.serviceimpl.AuthServiceImpl;
import com.inetz.googlesheetleadsync.serviceimpl.LeadFollowUpServiceImpl;
import com.inetz.googlesheetleadsync.serviceimpl.LeadServiceImpl;
import com.inetz.googlesheetleadsync.utils.JwtService;

class UserAccountFlowTests {

    @Test
    void counsellorCanUpdateOnlyTheirOwnFollowUpsOnAssignedLeads() {
        var followUps = mock(LeadFollowUpRepository.class);
        var leads = mock(LeadRepository.class);
        var access = mock(AccessService.class);
        var owner = User.builder().id(42L).role(Role.COUNSELLOR).build();
        var other = User.builder().id(43L).role(Role.COUNSELLOR).build();
        var lead = new Lead();
        lead.setId(17L);
        lead.setAssignedCounsellor(owner);
        var followUp = new LeadFollowUp();
        followUp.setId(18L);
        followUp.setLead(lead);
        followUp.setAssignedTo(owner);

        when(access.currentUser()).thenReturn(owner);
        when(followUps.findLeadIdByFollowUpId(18L)).thenReturn(Optional.of(17L));
        when(leads.lockById(17L)).thenReturn(Optional.of(lead));
        when(followUps.lockById(18L)).thenReturn(Optional.of(followUp));
        when(followUps.saveAndFlush(followUp)).thenReturn(followUp);

        var service = new LeadFollowUpServiceImpl(followUps, leads, mock(UserRepository.class), access);
        var request = new LeadFollowUpModel();
        request.setRemarks("Called today");
        request.setLeadStageAtTime("INTERESTED");
        var result = service.update(18L, request);
        assertEquals("Called today", result.getRemarks());
        assertEquals("INTERESTED", result.getLeadStageAtTime());
        assertEquals("NEW", lead.getLeadStage());

        followUp.setAssignedTo(other);
        assertEquals(HttpStatus.FORBIDDEN,
            assertThrows(ResponseStatusException.class, () -> service.update(18L, request)).getStatusCode());

        followUp.setAssignedTo(owner);
        lead.setAssignedCounsellor(other);
        assertEquals(HttpStatus.FORBIDDEN,
            assertThrows(ResponseStatusException.class, () -> service.update(18L, request)).getStatusCode());
        verify(followUps, times(1)).saveAndFlush(followUp);
    }

    @Test
    void newLeadsPreferMatchesAndFallBackToTheNormalRotation() {
        var leads = mock(LeadRepository.class);
        var users = mock(UserRepository.class);
        var service = new LeadServiceImpl(leads, users, mock(LeadFollowUpRepository.class), mock(AccessService.class));
        var general = User.builder().id(1L).role(Role.COUNSELLOR).build();
        var intern = User.builder().id(2L).role(Role.COUNSELLOR).programType("Internship").build();
        var anotherIntern = User.builder().id(3L).role(Role.COUNSELLOR).programType("Internship").build();
        when(users.lockEligibleCounsellors()).thenReturn(
            List.of(general, intern, anotherIntern),
            List.of(general, anotherIntern, intern),
            List.of(general, intern, anotherIntern)
        );
        when(leads.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
        var request = new LeadModel();
        request.setPhone("9999999991");
        request.setProgramType(" internship ");
        assertEquals(2L, service.createLead(request).getAssignedTo());
        assertEquals(3L, service.createLead(request).getAssignedTo());

        request.setProgramType("Certification");
        assertEquals(1L, service.createLead(request).getAssignedTo());
    }

    @Test
    void aProgramTypeChangeMovesTheLeadAndPendingFollowUpsOnlyWhenThereIsAMatch() {
        var leads = mock(LeadRepository.class);
        var users = mock(UserRepository.class);
        var followUps = mock(LeadFollowUpRepository.class);
        var access = mock(AccessService.class);
        var course = User.builder().id(1L).role(Role.COUNSELLOR).programType("Course").build();
        var intern = User.builder().id(2L).role(Role.COUNSELLOR).programType("Internship").build();
        var lead = new Lead();
        lead.setId(17L);
        lead.setAssignedCounsellor(course);
        lead.setProgramType("Course");
        var pending = new LeadFollowUp();
        pending.setAssignedTo(course);
        when(leads.lockById(17L)).thenReturn(Optional.of(lead));
        when(leads.saveAndFlush(lead)).thenReturn(lead);
        when(users.lockEligibleCounsellors()).thenReturn(List.of(course, intern));
        when(followUps.findByLead_IdAndStatusIgnoreCase(17L, "PENDING")).thenReturn(List.of(pending));
        when(access.currentUser()).thenReturn(course);

        var service = new LeadServiceImpl(leads, users, followUps, access);
        var request = new LeadModel();
        request.setProgramType("Certification");
        assertEquals(1L, service.updateLead(17L, request).getAssignedTo());
        verify(followUps, never()).saveAll(any());

        request.setProgramType("Internship");
        assertEquals(2L, service.updateLead(17L, request).getAssignedTo());
        assertEquals(2L, pending.getAssignedTo().getId());
        verify(followUps).saveAll(List.of(pending));
    }

    @Test
    void counsellorCreatesFollowUpsOnlyForTheirAssignedLeads() {
        var followUps = mock(LeadFollowUpRepository.class);
        var leads = mock(LeadRepository.class);
        var users = mock(UserRepository.class);
        var access = mock(AccessService.class);
        User counsellor = User.builder().id(42L).role(Role.COUNSELLOR).build();
        when(access.currentUser()).thenReturn(counsellor);

        var lead = new Lead();
        lead.setId(17L);
        lead.setAssignedCounsellor(counsellor);
        when(leads.lockById(17L)).thenReturn(Optional.of(lead));
        when(followUps.saveAndFlush(any())).thenAnswer(invocation -> invocation.getArgument(0));

        var request = new LeadFollowUpModel();
        request.setLeadId(17L);
        request.setType("EMAIL");
        request.setAssignedTo(99L);
        var service = new LeadFollowUpServiceImpl(followUps, leads, users, access);

        var result = service.create(request);
        assertEquals(42L, result.getAssignedTo());
        assertEquals("PENDING", result.getStatus());

        lead.setAssignedCounsellor(User.builder().id(99L).role(Role.COUNSELLOR).build());
        assertEquals(HttpStatus.FORBIDDEN,
            assertThrows(ResponseStatusException.class, () -> service.create(request)).getStatusCode());

        lead.setAssignedCounsellor(null);
        assertEquals(HttpStatus.FORBIDDEN,
            assertThrows(ResponseStatusException.class, () -> service.create(request)).getStatusCode());
        verify(followUps, times(1)).saveAndFlush(any());
    }

    @Test
    void counsellorCanLogInWithOnlyAUserAccount() {
        UserRepository users = mock(UserRepository.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        JwtService jwt = mock(JwtService.class);
        User user = User.builder().id(42L).email("c@example.com")
            .password("hash").role(Role.COUNSELLOR).active(true).build();
        when(users.findByEmailIgnoreCase("c@example.com")).thenReturn(Optional.of(user));
        when(encoder.matches("password", "hash")).thenReturn(true);
        when(jwt.generateAccessToken(user)).thenReturn("access");
        when(jwt.generateRefreshToken(user)).thenReturn("refresh");

        var tokens = new AuthServiceImpl(users, encoder, jwt, 60000)
            .login("c@example.com", "password");

        assertEquals("access", tokens.accessToken());
    }

    @Test
    void ownershipUsesUserIdAndRejectsAdministratorAsCounsellor() {
        UserRepository users = mock(UserRepository.class);
        User user = User.builder().id(42L).role(Role.COUNSELLOR).active(true).build();
        when(users.findById(42L)).thenReturn(Optional.of(user));
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken(42L, null));
        try {
            AccessService access = new AccessService(users, null);
            assertEquals(42L, access.currentCounsellorId());
            user.setRole(Role.ADMIN);
            assertThrows(AccessDeniedException.class, access::currentCounsellorId);
        } finally {
            SecurityContextHolder.clearContext();
        }
    }
}
