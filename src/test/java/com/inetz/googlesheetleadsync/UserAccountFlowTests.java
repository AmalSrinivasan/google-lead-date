package com.inetz.googlesheetleadsync;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.ArgumentMatchers.any;

import java.util.Optional;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.mock.web.MockMultipartFile;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import com.inetz.googlesheetleadsync.entity.Lead;
import com.inetz.googlesheetleadsync.entity.LeadFollowUp;
import com.inetz.googlesheetleadsync.entity.Role;
import com.inetz.googlesheetleadsync.entity.RefreshSession;
import com.inetz.googlesheetleadsync.entity.User;
import com.inetz.googlesheetleadsync.model.LeadFollowUpModel;
import com.inetz.googlesheetleadsync.model.LeadModel;
import com.inetz.googlesheetleadsync.repository.LeadFollowUpRepository;
import com.inetz.googlesheetleadsync.repository.LeadRepository;
import com.inetz.googlesheetleadsync.repository.RefreshSessionRepository;
import com.inetz.googlesheetleadsync.repository.UserRepository;
import com.inetz.googlesheetleadsync.security.AccessService;
import com.inetz.googlesheetleadsync.serviceimpl.AuthServiceImpl;
import com.inetz.googlesheetleadsync.serviceimpl.LeadFollowUpServiceImpl;
import com.inetz.googlesheetleadsync.serviceimpl.LeadServiceImpl;
import com.inetz.googlesheetleadsync.utils.JwtService;
import com.inetz.googlesheetleadsync.utils.LeadExcelReader;

class UserAccountFlowTests {

    @Test
    void excelUploadUsesTheUploaderOrTheAdminSelectedCounsellor() throws Exception {
        byte[] spreadsheet;
        try (var workbook = new XSSFWorkbook(); var output = new java.io.ByteArrayOutputStream()) {
            var sheet = workbook.createSheet();
            var headers = sheet.createRow(0);
            headers.createCell(0).setCellValue("Name");
            headers.createCell(1).setCellValue("Phone");
            headers.createCell(2).setCellValue("Program Type");
            headers.createCell(3).setCellValue("Remarks");
            var row = sheet.createRow(1);
            row.createCell(0).setCellValue("Test lead");
            row.createCell(1).setCellValue(9876543210d);
            row.createCell(2).setCellValue("Internship");
            row.createCell(3).setCellValue("Call after 5 PM");
            var incomplete = sheet.createRow(2);
            incomplete.createCell(1).setCellValue(9876543211d);
            var withoutRemarks = sheet.createRow(3);
            withoutRemarks.createCell(0).setCellValue("No remarks");
            withoutRemarks.createCell(1).setCellValue(9876543212d);
            withoutRemarks.createCell(3).setCellValue("   ");
            workbook.write(output);
            spreadsheet = output.toByteArray();
        }
        var file = new MockMultipartFile("file", "leads.xlsx", "application/octet-stream", spreadsheet);
        var leads = mock(LeadRepository.class);
        var users = mock(UserRepository.class);
        var followUps = mock(LeadFollowUpRepository.class);
        var access = mock(AccessService.class);
        var counsellor = User.builder().id(3L).role(Role.COUNSELLOR).build();
        var selected = User.builder().id(4L).role(Role.COUNSELLOR).build();
        when(access.currentUser()).thenReturn(counsellor, User.builder().id(1L).role(Role.ADMIN).build());
        when(users.findByIdAndRole(4L, Role.COUNSELLOR)).thenReturn(Optional.of(selected));
        when(leads.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
        var service = new LeadServiceImpl(leads, users, followUps, access, mock(com.inetz.googlesheetleadsync.serviceimpl.LeadFieldOptionService.class));

        var selfImport = service.importExcelLeads(LeadExcelReader.read(file), 4L);
        var adminImport = service.importExcelLeads(LeadExcelReader.read(file), 4L);
        assertEquals(3L, selfImport.assignedTo());
        assertEquals(4L, adminImport.assignedTo());
        assertEquals(2, selfImport.imported());
        assertEquals(1, selfImport.skipped());
        assertEquals(3, selfImport.errors().get(0).rowNumber());
        var imported = ArgumentCaptor.forClass(Lead.class);
        verify(leads, times(4)).saveAndFlush(imported.capture());
        assertEquals(List.of(3L, 3L, 4L, 4L), imported.getAllValues().stream()
            .map(lead -> lead.getAssignedCounsellor().getId()).toList());
        assertEquals("9876543210", imported.getAllValues().get(0).getPhone());
        assertEquals("Internship", imported.getAllValues().get(0).getProgramType());
        var created = ArgumentCaptor.forClass(LeadFollowUp.class);
        verify(followUps, times(4)).save(created.capture());
        assertEquals("Call after 5 PM", created.getAllValues().get(0).getRemarks());
        assertEquals(null, created.getAllValues().get(1).getRemarks());
        assertEquals("Call after 5 PM", created.getAllValues().get(2).getRemarks());
        assertEquals(null, created.getAllValues().get(3).getRemarks());
        assertEquals(List.of("PENDING", "PENDING", "PENDING", "PENDING"),
            created.getAllValues().stream().map(LeadFollowUp::getStatus).toList());
        verify(users, never()).lockEligibleCounsellors();
    }

    @Test
    void firstAssignmentCreatesOnePendingCallAndReassignmentDoesNotCreateAnother() {
        var leads = mock(LeadRepository.class);
        var users = mock(UserRepository.class);
        var followUps = mock(LeadFollowUpRepository.class);
        var access = mock(AccessService.class);
        when(access.currentUser()).thenReturn(User.builder().id(1L).role(Role.ADMIN).build());
        var service = new LeadServiceImpl(leads, users, followUps, access, mock(com.inetz.googlesheetleadsync.serviceimpl.LeadFieldOptionService.class));
        var first = User.builder().id(3L).active(true).role(Role.COUNSELLOR).build();
        var second = User.builder().id(4L).active(true).role(Role.COUNSELLOR).build();
        var persisted = ArgumentCaptor.forClass(Lead.class);
        when(leads.saveAndFlush(any())).thenAnswer(call -> {
            Lead saved = call.getArgument(0);
            saved.setId(25L);
            return saved;
        });
        when(users.findByIdAndRole(3L, Role.COUNSELLOR)).thenReturn(Optional.of(first));
        when(users.findByIdAndRole(4L, Role.COUNSELLOR)).thenReturn(Optional.of(second));

        var request = new LeadModel();
        request.setPhone("9999999991");
        service.createLead(request);
        verify(leads).saveAndFlush(persisted.capture());
        Lead lead = persisted.getValue();
        verify(followUps, never()).save(any());
        when(leads.lockById(25L)).thenReturn(Optional.of(lead));

        service.reassignLead(25L, 3L);
        var created = ArgumentCaptor.forClass(LeadFollowUp.class);
        verify(followUps).save(created.capture());
        var followUp = created.getValue();
        assertEquals(25L, followUp.getLead().getId());
        assertEquals(3L, followUp.getAssignedTo().getId());
        assertEquals("CALL", followUp.getType());
        assertEquals("PENDING", followUp.getStatus());
        assertEquals(lead.getAssignedAt(), followUp.getScheduledAt());

        when(followUps.findByLead_IdAndStatusIgnoreCase(25L, "PENDING")).thenReturn(List.of(followUp));
        service.reassignLead(25L, 4L);
        verify(followUps, times(1)).save(any());
        assertEquals(4L, followUp.getAssignedTo().getId());
    }

    @Test
    void counsellorBulkTransferValidatesTheWholeSelectionBeforeChangingOwners() {
        var leads = mock(LeadRepository.class);
        var users = mock(UserRepository.class);
        var followUps = mock(LeadFollowUpRepository.class);
        var access = mock(AccessService.class);
        var owner = User.builder().id(3L).role(Role.COUNSELLOR).build();
        var destination = User.builder().id(4L).role(Role.COUNSELLOR).build();
        when(access.currentUser()).thenReturn(owner);
        when(users.findByIdAndRole(4L, Role.COUNSELLOR)).thenReturn(Optional.of(destination));
        var first = new Lead();
        first.setId(25L);
        first.setAssignedCounsellor(owner);
        var second = new Lead();
        second.setId(26L);
        second.setAssignedCounsellor(destination);
        when(leads.lockById(25L)).thenReturn(Optional.of(first));
        when(leads.lockById(26L)).thenReturn(Optional.of(second));
        when(leads.saveAllAndFlush(any())).thenReturn(List.of(first, second));
        var pending = new LeadFollowUp();
        pending.setAssignedTo(owner);
        when(followUps.findByLead_IdAndStatusIgnoreCase(25L, "PENDING")).thenReturn(List.of(pending));
        var service = new LeadServiceImpl(leads, users, followUps, access, mock(com.inetz.googlesheetleadsync.serviceimpl.LeadFieldOptionService.class));

        assertThrows(AccessDeniedException.class, () -> service.transferSelectedLeads(List.of(25L, 26L), 4L));
        assertEquals(3L, first.getAssignedCounsellor().getId());
        verify(leads, never()).saveAllAndFlush(any());

        second.setAssignedCounsellor(owner);
        var result = service.transferSelectedLeads(List.of(26L, 25L), 4L);
        assertEquals(List.of(4L, 4L), result.stream().map(LeadModel::getAssignedTo).toList());
        assertEquals(4L, pending.getAssignedTo().getId());
    }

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

        var service = new LeadFollowUpServiceImpl(followUps, leads, mock(UserRepository.class), access, mock(com.inetz.googlesheetleadsync.serviceimpl.LeadFieldOptionService.class));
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
    void counsellorManuallyCreatedLeadIsAssignedToCreator() {
        var leads = mock(LeadRepository.class);
        var users = mock(UserRepository.class);
        var followUps = mock(LeadFollowUpRepository.class);
        var access = mock(AccessService.class);
        var creator = User.builder().id(12L).role(Role.COUNSELLOR).active(true).build();
        when(access.currentUser()).thenReturn(creator);
        when(leads.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
        var service = new LeadServiceImpl(leads, users, followUps, access, mock(com.inetz.googlesheetleadsync.serviceimpl.LeadFieldOptionService.class));
        var request = new LeadModel();
        request.setPhone("9999999991");
        request.setAssignedTo(99L);
        var result = service.createLead(request);
        assertEquals(12L, result.getAssignedTo());
        var saved = ArgumentCaptor.forClass(LeadFollowUp.class);
        verify(followUps).save(saved.capture());
        assertEquals(12L, saved.getValue().getAssignedTo().getId());
        assertEquals("PENDING", saved.getValue().getStatus());
        verify(users, never()).lockEligibleCounsellors();
    }

    @Test
    void newLeadsPreferMatchesAndFallBackToTheNormalRotation() {
        var leads = mock(LeadRepository.class);
        var users = mock(UserRepository.class);
        var followUps = mock(LeadFollowUpRepository.class);
        var access = mock(AccessService.class);
        when(access.currentUser()).thenReturn(User.builder().id(99L).role(Role.ADMIN).build());
        var service = new LeadServiceImpl(leads, users, followUps, access, mock(com.inetz.googlesheetleadsync.serviceimpl.LeadFieldOptionService.class));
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
        verify(followUps, times(3)).save(any());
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

        var service = new LeadServiceImpl(leads, users, followUps, access, mock(com.inetz.googlesheetleadsync.serviceimpl.LeadFieldOptionService.class));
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
        var service = new LeadFollowUpServiceImpl(followUps, leads, users, access, mock(com.inetz.googlesheetleadsync.serviceimpl.LeadFieldOptionService.class));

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
        var sessions = mock(RefreshSessionRepository.class);
        var tokens = new AuthServiceImpl(users, encoder, jwt, sessions, 60000, 60000)
            .login("c@example.com", "password");

        assertEquals("access", tokens.accessToken());
    }

    @Test
    void refreshRotatesTheSessionAndLogoutRevokesIt() {
        var users = mock(UserRepository.class);
        var jwt = mock(JwtService.class);
        var sessions = mock(RefreshSessionRepository.class);
        var user = User.builder().id(42L).active(true).role(Role.COUNSELLOR).build();
        when(users.findById(42L)).thenReturn(Optional.of(user));
        var initial = new RefreshSession("stored", 42L, 0, java.time.Instant.now().plusSeconds(60));
        var rotated = new RefreshSession("rotated", 42L, 0, java.time.Instant.now().plusSeconds(60));
        when(sessions.lockByTokenHash(any()))
            .thenReturn(Optional.of(initial), Optional.empty(), Optional.of(rotated));
        var service = new AuthServiceImpl(users, mock(PasswordEncoder.class), jwt, sessions, 60000, 60000);
        String oldToken = "a".repeat(43);

        var tokens = service.refresh(oldToken);
        verify(sessions).delete(initial);
        verify(sessions).save(any(RefreshSession.class));
        assertNotEquals(oldToken, tokens.refreshToken());
        assertEquals(HttpStatus.UNAUTHORIZED,
            assertThrows(ResponseStatusException.class, () -> service.refresh(oldToken)).getStatusCode());

        service.logout(tokens.refreshToken());
        verify(sessions).delete(rotated);
        assertEquals(0, user.getTokenVersion());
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
