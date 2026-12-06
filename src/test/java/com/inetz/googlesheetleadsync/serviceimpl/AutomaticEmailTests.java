package com.inetz.googlesheetleadsync.serviceimpl;

import com.inetz.googlesheetleadsync.controller.EmailTemplateController;
import com.inetz.googlesheetleadsync.entity.EmailTemplate;
import com.inetz.googlesheetleadsync.entity.GmailSender;
import com.inetz.googlesheetleadsync.entity.Lead;
import com.inetz.googlesheetleadsync.entity.LeadFollowUp;
import com.inetz.googlesheetleadsync.entity.Role;
import com.inetz.googlesheetleadsync.entity.User;
import com.inetz.googlesheetleadsync.repository.EmailTemplateRepository;
import com.inetz.googlesheetleadsync.repository.GmailSenderRepository;
import com.inetz.googlesheetleadsync.repository.LeadFollowUpRepository;
import com.inetz.googlesheetleadsync.repository.LeadRepository;
import com.inetz.googlesheetleadsync.security.AccessService;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

import java.time.LocalDateTime;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class AutomaticEmailTests {

    private static final byte[] PNG = Base64.getDecoder().decode(
        "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+a2n8AAAAASUVORK5CYII="
    );

    private final GmailSenderRepository history = mock(GmailSenderRepository.class);
    private final LeadFollowUpRepository followUps = mock(LeadFollowUpRepository.class);
    private final LeadRepository leads = mock(LeadRepository.class);
    private final EmailTemplateRepository templates = mock(EmailTemplateRepository.class);
    private final JavaMailSender mail = mock(JavaMailSender.class);
    private final AccessService access = mock(AccessService.class);
    private final Lead lead = new Lead();
    private final LeadFollowUp followUp = new LeadFollowUp();
    private GmailSenderServiceImpl service;

    @BeforeEach
    void setUp() {
        User assignee = User.builder().id(13L).role(Role.COUNSELLOR).active(true).build();
        lead.setId(21L);
        lead.setEmail("lead@example.com");
        lead.setEmailConsent(true);
        lead.setAssignedCounsellor(assignee);
        lead.setAssignedAt(LocalDateTime.of(2025, 1, 1, 9, 0));
        followUp.setId(34L);
        followUp.setLead(lead);
        followUp.setAssignedTo(assignee);
        followUp.setType("EMAIL");
        followUp.setCreatedAt(LocalDateTime.of(2025, 1, 1, 9, 0));

        var transactions = mock(PlatformTransactionManager.class);
        when(transactions.getTransaction(any())).thenAnswer(call -> new SimpleTransactionStatus());
        when(followUps.lockById(34L)).thenReturn(Optional.of(followUp));
        when(leads.lockById(21L)).thenReturn(Optional.of(lead));
        when(leads.findById(21L)).thenReturn(Optional.of(lead));
        when(mail.createMimeMessage()).thenAnswer(call ->
            new MimeMessage(Session.getInstance(new Properties()))
        );
        when(history.saveAndFlush(any())).thenAnswer(call -> {
            GmailSender record = call.getArgument(0);
            record.setId(55L);
            when(history.findById(55L)).thenReturn(Optional.of(record));
            return record;
        });

        service = new GmailSenderServiceImpl(
            history, followUps, leads, mail, access,
            mock(EntityManager.class), templates, transactions, "sender@example.com"
        );
    }

    @Test
    void anAssignedLeadReceivesTheSavedImageWithoutUsingAFollowUp() throws Exception {
        EmailTemplate template = useSharedTemplate(1);
        template.setImageFilename("brochure.png");
        template.setImageContentType("image/png");
        template.setImageData(PNG);

        service.sendAutomatic(21L, template.getId());

        ArgumentCaptor<MimeMessage> sent = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mail).send(sent.capture());
        var multipart = (jakarta.mail.Multipart) sent.getValue().getContent();
        var attachment = multipart.getBodyPart(1);
        assertEquals("brochure.png", attachment.getFileName());
        assertArrayEquals(PNG, attachment.getInputStream().readAllBytes());
        GmailSender record = history.findById(55L).orElseThrow();
        assertEquals(List.of("brochure.png"), record.getAttachmentNames());
        assertNull(record.getFollowUp());
        assertEquals(21L, record.getAutomaticLead().getId());
        assertEquals(lead.getAssignedAt(), record.getScheduledAt());
        assertEquals(1, lead.getAutomaticEmailSentCount());
        assertEquals(0, lead.getManualEmailSentCount());
        assertEquals("PENDING", followUp.getStatus());
        verifyNoInteractions(followUps);
    }

    @Test
    void automationContinuesPastSevenAndManualSendStillWorks() {
        lead.setAutomaticEmailSentCount(7);
        var template = useSharedTemplate(8);
        service.sendAutomatic(21L, template.getId());
        assertEquals(8, lead.getAutomaticEmailSentCount());
        verify(mail, times(1)).send(any(MimeMessage.class));

        when(access.currentUser()).thenReturn(followUp.getAssignedTo());
        when(history.countByFollowUp_Lead_IdAndAutomaticStepIsNullAndStatus(21L, "SENT")).thenReturn(1L);
        var image = new MockMultipartFile("attachments", "brochure.png", "image/png", PNG);
        var result = service.sendEmail(34L, "Manual subject", "Manual message",
            new MockMultipartFile[] {image});

        verify(mail, times(2)).send(any(MimeMessage.class));
        assertEquals(List.of("brochure.png"), result.getAttachmentNames());
        assertEquals(8, lead.getAutomaticEmailSentCount());
        assertEquals(1, lead.getManualEmailSentCount());
    }

    @Test
    void anExistingTemplateAttemptSkipsOnlyThatTemplate() {
        var first = useSharedTemplate(1);
        var second = useSharedTemplate(2);
        second.setScopeId(13L);
        lead.setEmail(" LEAD@example.com ");
        when(history.hasTemplateAttempt(first.getId(), "lead@example.com")).thenReturn(true);

        service.sendAutomatic(21L, first.getId());

        verifyNoInteractions(mail);
        assertEquals(0, lead.getAutomaticEmailSentCount());
        service.sendAutomatic(21L, second.getId());
        verify(mail).send(any(MimeMessage.class));
        assertEquals(1, lead.getAutomaticEmailSentCount());
    }

    @Test
    void templatesUseIndependentDatesAndOnlyDueTemplatesAreReturnedInOrder() {
        var fixed = mock(EmailTemplateRepository.Timing.class);
        when(fixed.getId()).thenReturn(1L);
        when(fixed.getSendAt()).thenReturn(lead.getAssignedAt().plusDays(2));
        var delayed = mock(EmailTemplateRepository.Timing.class);
        when(delayed.getId()).thenReturn(2L);
        when(delayed.getDelayMinDays()).thenReturn(1);
        when(delayed.getDelayMaxDays()).thenReturn(1);
        var future = mock(EmailTemplateRepository.Timing.class);
        when(future.getId()).thenReturn(3L);
        when(future.getSendAt()).thenReturn(lead.getAssignedAt().plusDays(5));
        when(templates.findUnsentTimings(13L, "lead@example.com"))
            .thenReturn(List.of(future, fixed, delayed));
        assertEquals(List.of(2L, 1L), service.dueTemplateIds(21L, lead.getAssignedAt().plusDays(2)));
    }

    @Test
    void aPdfUploadedToTheTemplateIsAttachedToTheAutomaticEmail() throws Exception {
        byte[] pdf = "%PDF-1.4\n%%EOF".getBytes(StandardCharsets.US_ASCII);
        var file = new MockMultipartFile("attachment", "brochure.pdf", "application/pdf", pdf);
        when(access.currentUser()).thenReturn(lead.getAssignedCounsellor());
        when(templates.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
        var request = new EmailTemplateController.TemplateRequest(
            "Brochure", "Your brochure", "Please see the attachment.", null, 0, 0, true
        );
        EmailTemplate template = new EmailTemplateController(templates, access)
            .saveWithAttachment(12, request, null, file).data();
        template.setId(90L);
        when(templates.findById(90L)).thenReturn(Optional.of(template));

        service.sendAutomatic(21L, 90L);

        ArgumentCaptor<MimeMessage> sent = ArgumentCaptor.forClass(MimeMessage.class);
        verify(mail).send(sent.capture());
        var multipart = (jakarta.mail.Multipart) sent.getValue().getContent();
        var attachment = multipart.getBodyPart(1);
        assertEquals("application/pdf", template.getImageContentType());
        assertEquals("brochure.pdf", attachment.getFileName());
        assertArrayEquals(pdf, attachment.getInputStream().readAllBytes());
    }

    private EmailTemplate useSharedTemplate(int step) {
        EmailTemplate template = new EmailTemplate();
        template.setId(88L + step);
        template.setSubject("Follow-up");
        template.setBody("Thank you for your enquiry.");
        template.setActive(true);
        when(templates.findById(template.getId())).thenReturn(Optional.of(template));
        return template;
    }
}
