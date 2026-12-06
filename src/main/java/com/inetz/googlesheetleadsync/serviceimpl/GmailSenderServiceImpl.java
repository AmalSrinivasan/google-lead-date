
package com.inetz.googlesheetleadsync.serviceimpl;

import com.inetz.googlesheetleadsync.entity.*;
import com.inetz.googlesheetleadsync.model.GmailSenderModel;
import com.inetz.googlesheetleadsync.repository.*;
import com.inetz.googlesheetleadsync.security.AccessService;
import com.inetz.googlesheetleadsync.service.GmailSenderService;
import com.inetz.googlesheetleadsync.utils.EmailImageAttachment;

import jakarta.mail.internet.MimeMessage;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpStatus;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;

@Service
public class GmailSenderServiceImpl implements GmailSenderService {

    private static final ZoneId EMAIL_ZONE = ZoneId.of("Asia/Kolkata");
    private static final Set<String> CLOSED_STAGES = Set.of(
        "CLOSED", "CONVERTED", "ENROLLED", "LOST"
    );

    private final GmailSenderRepository gmailRepository;
    private final LeadFollowUpRepository followUpRepository;
    private final LeadRepository leadRepository;
    private final JavaMailSender mailSender;
    private final AccessService accessService;
    private final EntityManager entityManager;
    private final EmailTemplateRepository templates;
    private final TransactionTemplate transactionTemplate;
    private final String senderEmail;

    public GmailSenderServiceImpl(
            GmailSenderRepository gmailRepository,
            LeadFollowUpRepository followUpRepository,
            LeadRepository leadRepository,
            JavaMailSender mailSender,
            AccessService accessService,
            EntityManager entityManager,
            EmailTemplateRepository templates,
            PlatformTransactionManager transactionManager,
            @Value("${spring.mail.username}")
            String senderEmail) {

        this.gmailRepository = gmailRepository;
        this.followUpRepository = followUpRepository;
        this.leadRepository = leadRepository;
        this.mailSender = mailSender;
        this.accessService = accessService;
        this.entityManager = entityManager;
        this.templates = templates;
        this.transactionTemplate =
            new TransactionTemplate(transactionManager);
        this.senderEmail = senderEmail;
    }

    // =========================================
    // 1. FIND EMAIL HISTORY
    // =========================================

    private GmailSender find(Long id) {

        return gmailRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "GmailSender record not found"
            ));
    }

    // =========================================
    // 2. CONVERT ENTITY TO MODEL
    // =========================================

    private GmailSenderModel toModel(GmailSender gmail) {

        GmailSenderModel model = new GmailSenderModel();

        LeadFollowUp followUp = gmail.getFollowUp();

        model.setId(gmail.getId());
        if (followUp != null) {
            model.setFollowUpId(followUp.getId());
            model.setLeadId(followUp.getLead().getId());
            model.setCounsellorId(followUp.getAssignedTo() == null ? null : followUp.getAssignedTo().getId());
        } else {
            model.setLeadId(gmail.getAutomaticLead().getId());
            model.setCounsellorId(gmail.getAutomaticCounsellorId());
        }

        model.setSenderEmail(gmail.getSenderEmail());
        model.setRecipientEmail(gmail.getRecipientEmail());
        model.setSubject(gmail.getSubject());
        model.setMessage(gmail.getMessage());

        model.setAttachmentNames(
            gmail.getAttachmentNames() == null
                ? new ArrayList<>()
                : new ArrayList<>(gmail.getAttachmentNames())
        );

        model.setStatus(gmail.getStatus());
        model.setErrorMessage(gmail.getErrorMessage());
        model.setCreatedAt(gmail.getCreatedAt());
        model.setSentAt(gmail.getSentAt());
        model.setScheduledAt(gmail.getScheduledAt());
        model.setAutomaticStep(gmail.getAutomaticStep());
        model.setEmailTemplateId(
            gmail.getEmailTemplate() == null ? null : gmail.getEmailTemplate().getId()
        );

        model.setMailCount(
            gmailRepository.countByRecipientEmailIgnoreCaseAndStatus(
                gmail.getRecipientEmail(),
                "SENT"
            )
        );

        return model;
    }

    // =========================================
    // 3. VALIDATE ATTACHMENTS
    // =========================================

    private List<String> validateAttachments(
            MultipartFile[] attachments) {

        List<String> names = new ArrayList<>();

        if (attachments == null) {
            return names;
        }

        if (attachments.length > 5) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Maximum 5 attachments allowed"
            );
        }

        long totalSize = 0;

        for (MultipartFile file : attachments) {

            if (file == null || file.isEmpty()) {
                continue;
            }

            if (file.getSize() > 10 * 1024 * 1024) {
                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Each attachment must be 10 MB or less"
                );
            }

            totalSize += file.getSize();

            if (totalSize > 20 * 1024 * 1024) {
                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Total attachments must be 20 MB or less"
                );
            }

            String name = EmailImageAttachment.filename(file);
            String lower = name.toLowerCase(Locale.ROOT);
            String imageType = EmailImageAttachment.contentType(name);

            if (imageType != null) {
                EmailImageAttachment.validate(file, imageType);
            } else if (!lower.endsWith(".pdf")
                    && !lower.endsWith(".doc")
                    && !lower.endsWith(".docx")) {

                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Only PDF, DOC, DOCX, JPG and PNG allowed"
                );
            }

            names.add(name);
        }

        return names;
    }

    // =========================================
    // 4. SEND EMAIL FOR ANY FOLLOW-UP TYPE
    // =========================================

    @Override
    public GmailSenderModel sendEmail(
            Long followUpId,
            String subject,
            String message,
            MultipartFile[] attachments) {

        if (followUpId == null || followUpId <= 0) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Valid followUpId is required"
            );
        }

        if (subject == null || subject.isBlank()
                || message == null || message.isBlank()) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Subject and message are required"
            );
        }

        List<String> fileNames =
            validateAttachments(attachments);

        // STEP 1: Create separate PROCESSING record
        // for the supplied follow-up ID.

        Long gmailId = transactionTemplate.execute(tx -> {

            User sender = accessService.currentUser();
            LeadFollowUp followUp = followUpRepository
                .lockById(followUpId)
                .orElseThrow(() -> new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Follow-up not found: " + followUpId
                ));

            Lead lead = followUp.getLead();
            if (sender.getRole() == Role.COUNSELLOR &&
                    (lead == null || lead.getAssignedCounsellor() == null ||
                     !sender.getId().equals(lead.getAssignedCounsellor().getId()) ||
                     followUp.getAssignedTo() == null ||
                     !sender.getId().equals(followUp.getAssignedTo().getId()))) {
                throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "You can send email only for your assigned follow-ups and leads"
                );
            }

            // No restriction on follow-up type:
            // CALL, EMAIL, WHATSAPP, MEETING, etc.

            if (!"PENDING".equalsIgnoreCase(
                    followUp.getStatus())) {

                throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Follow-up must be PENDING"
                );
            }

            // Prevent repeated email attempt
            // for the same follow-up ID.

            if (gmailRepository.existsByFollowUp_Id(followUpId)) {

                throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Gmail already attempted for this follow-up"
                );
            }

            if (followUp.getAssignedTo() == null) {
                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "User not assigned"
                );
            }

            if (lead == null ||
                    lead.getEmail() == null ||
                    lead.getEmail().isBlank()) {

                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Candidate email is missing"
                );
            }

            if (!Boolean.TRUE.equals(
                    lead.getEmailConsent())) {

                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Candidate email consent is required"
                );
            }

            GmailSender gmail = new GmailSender();

            gmail.setFollowUp(followUp);
            gmail.setSenderEmail(senderEmail);

            gmail.setRecipientEmail(
                lead.getEmail()
                    .trim()
                    .toLowerCase(Locale.ROOT)
            );

            gmail.setSubject(subject.trim());
            gmail.setMessage(message);
            gmail.setAttachmentNames(fileNames);
            gmail.setStatus("PROCESSING");

            return gmailRepository
                .saveAndFlush(gmail)
                .getId();
        });

        return deliver(gmailId, subject, message, attachments, fileNames, null);
    }

    List<Long> dueTemplateIds(Long leadId, LocalDateTime now) {
        return transactionTemplate.execute(tx -> {
            Lead lead = leadRepository.findById(leadId).orElse(null);
            if (!eligibleForAutomation(lead)) {
                return List.of();
            }
            return templates.findUnsentTimings(lead.getAssignedCounsellor().getId(), recipient(lead))
                .stream()
                .map(template -> new DueTemplate(template.getId(), scheduledAt(lead, template.getId(),
                    template.getSendAt(), template.getDelayMinDays(), template.getDelayMaxDays())))
                .filter(template -> !template.scheduledAt().isAfter(now))
                .sorted(Comparator.comparing(DueTemplate::scheduledAt).thenComparing(DueTemplate::id))
                .map(DueTemplate::id)
                .toList();
        });
    }

    void sendAutomatic(Long leadId, Long templateId) {
        AutomaticEmail email = transactionTemplate.execute(tx -> claimAutomatic(leadId, templateId));
        if (email != null) {
            deliver(email.id(), email.subject(), email.message(), null, List.of(), email.image());
        }
    }

    private boolean eligibleForAutomation(Lead lead) {
        if (lead == null) {
            return false;
        }
        User assignee = lead.getAssignedCounsellor();
        String stage = lead.getLeadStage();
        return Boolean.TRUE.equals(lead.getEmailConsent())
            && lead.getEmail() != null && !lead.getEmail().isBlank()
            && assignee != null && assignee.isActive() && assignee.getRole() == Role.COUNSELLOR
            && (stage == null || !CLOSED_STAGES.contains(stage.strip().toUpperCase(Locale.ROOT)));
    }

    private String recipient(Lead lead) {
        return lead.getEmail().strip().toLowerCase(Locale.ROOT);
    }

    private LocalDateTime scheduledAt(
            Lead lead, Long templateId, LocalDateTime fixedDate, int minDays, int maxDays) {
        if (fixedDate != null) {
            return fixedDate;
        }
        LocalDateTime base = lead.getAssignedAt() == null ? lead.getCreatedAt() : lead.getAssignedAt();
        int delay = minDays + Math.floorMod(
            Objects.hash(lead.getId(), templateId, base), maxDays - minDays + 1
        );
        return base.plusDays(delay);
    }

    private AutomaticEmail claimAutomatic(Long leadId, Long templateId) {
        Lead lead = leadRepository.lockById(leadId).orElse(null);
        if (!eligibleForAutomation(lead)) {
            return null;
        }
        Long ownerId = lead.getAssignedCounsellor().getId();
        EmailTemplate template = templates.findById(templateId).orElse(null);
        String recipient = recipient(lead);
        if (template == null || template.isDeleted() || !template.isActive()
                || (template.getScopeId() != 0 && template.getScopeId() != ownerId)
                || gmailRepository.hasTemplateAttempt(templateId, recipient)) {
            return null;
        }
        LocalDateTime scheduled = scheduledAt(lead, templateId, template.getSendAt(),
            template.getDelayMinDays(), template.getDelayMaxDays());
        if (scheduled.isAfter(LocalDateTime.now(EMAIL_ZONE))) {
            return null;
        }

        GmailSender gmail = new GmailSender();
        gmail.setAutomaticLead(lead);
        gmail.setAutomaticCounsellorId(ownerId);
        gmail.setAutomaticRecipient(recipient);
        gmail.setEmailTemplate(template);
        gmail.setScheduledAt(scheduled);
        gmail.setSenderEmail(senderEmail);
        gmail.setRecipientEmail(recipient);
        gmail.setSubject(template.getSubject());
        gmail.setMessage(template.getBody());
        TemplateImage image = null;
        if (template.getImageData() != null) {
            image = new TemplateImage(template.getImageFilename(), template.getImageContentType(),
                template.getImageData());
            gmail.setAttachmentNames(List.of(image.filename()));
        }
        return new AutomaticEmail(
            gmailRepository.saveAndFlush(gmail).getId(), gmail.getSubject(), gmail.getMessage(), image
        );
    }

    private record DueTemplate(Long id, LocalDateTime scheduledAt) {}

    private record AutomaticEmail(Long id, String subject, String message, TemplateImage image) {}

    private record TemplateImage(String filename, String contentType, byte[] data) {}

    private GmailSenderModel deliver(
            Long gmailId, String subject, String message,
            MultipartFile[] attachments, List<String> fileNames, TemplateImage image) {

        Exception sendError = null;

        try {

            String recipient = transactionTemplate.execute(
                tx -> find(gmailId).getRecipientEmail()
            );

            MimeMessage mime =
                mailSender.createMimeMessage();

            MimeMessageHelper helper =
                new MimeMessageHelper(
                    mime,
                    true,
                    "UTF-8"
                );

            helper.setFrom(senderEmail);
            helper.setTo(recipient);
            helper.setSubject(subject.trim());
            helper.setText(message, false);

            if (image != null) {
                helper.addAttachment(image.filename(), new ByteArrayResource(image.data()), image.contentType());
            }

            if (attachments != null) {

                int index = 0;

                for (MultipartFile file : attachments) {

                    if (file == null || file.isEmpty()) {
                        continue;
                    }

                    helper.addAttachment(
                        fileNames.get(index++),
                        new ByteArrayResource(file.getBytes())
                    );
                }
            }

            mailSender.send(mime);

        } catch (Exception e) {
            sendError = e;
        }

        // STEP 3: Save SENT or FAILED status
        // against the same GmailSender record.

        final Exception error = sendError;

        return transactionTemplate.execute(tx -> {

            GmailSender gmail = find(gmailId);

            if (error == null) {

                LeadFollowUp followUp = gmail.getFollowUp() == null ? null :
                    followUpRepository.lockById(gmail.getFollowUp().getId()).orElseThrow();
                Lead lead = followUp == null ? gmail.getAutomaticLead() : followUp.getLead();
                entityManager.refresh(lead, LockModeType.PESSIMISTIC_WRITE);

                gmail.setStatus("SENT");
                gmail.setSentAt(LocalDateTime.now(EMAIL_ZONE));
                gmail.setErrorMessage(null);

                if (followUp == null) {
                    lead.setAutomaticEmailSentCount(lead.getAutomaticEmailSentCount() + 1);
                } else {
                    gmailRepository.flush();
                    lead.setManualEmailSentCount(Math.toIntExact(
                        gmailRepository.countByFollowUp_Lead_IdAndAutomaticStepIsNullAndStatus(
                            lead.getId(), "SENT"
                        )
                    ));
                }

                // Complete EMAIL follow-ups automatically.
                // Other follow-up types retain their status
                // because sending an email does not mean
                // the call/meeting/WhatsApp follow-up is done.

                if (followUp != null && "EMAIL".equalsIgnoreCase(
                        followUp.getType())) {

                    followUp.setStatus("COMPLETED");
                    followUp.setCompletedAt(gmail.getSentAt());
                    followUp.setCompletedBy(
                        followUp.getAssignedTo()
                    );
                    followUp.setOutcome("Email Sent");

                    followUpRepository.save(followUp);
                }

            } else {

                gmail.setStatus("FAILED");

                gmail.setErrorMessage(
                    "Gmail submission error: "
                    + error.getClass().getSimpleName()
                );
            }

            gmailRepository.saveAndFlush(gmail);

            return toModel(gmail);
        });
    }

    // =========================================
    // 5. GET EMAIL HISTORY BY ID
    // =========================================

    @Override
    @Transactional(readOnly = true)
    public GmailSenderModel getById(Long id) {
        return toModel(find(id));
    }

    // =========================================
    // 6. GET ALL EMAIL HISTORY
    // =========================================

    @Override
    @Transactional(readOnly = true)
    public List<GmailSenderModel> getAll() {

        return gmailRepository
            .findAllByOrderByCreatedAtDesc()
            .stream()
            .map(this::toModel)
            .toList();
    }

    // =========================================
    // 7. GET EMAIL HISTORY BY LEAD ID
    // =========================================

    @Override
    @Transactional(readOnly = true)
    public List<GmailSenderModel> getByLead(Long leadId) {

        if (!leadRepository.existsById(leadId)) {
            throw new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Lead not found"
            );
        }

        return gmailRepository
            .findByLeadId(
                leadId
            )
            .stream()
            .map(this::toModel)
            .toList();
    }

    // =========================================
    // 8. GET EMAIL HISTORY BY FOLLOW-UP ID
    // =========================================

    @Override
    @Transactional(readOnly = true)
    public List<GmailSenderModel> getByFollowUp(
            Long followUpId) {

        if (!followUpRepository.existsById(followUpId)) {
            throw new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Follow-up not found"
            );
        }

        return gmailRepository
            .findByFollowUp_IdOrderByCreatedAtDesc(
                followUpId
            )
            .stream()
            .map(this::toModel)
            .toList();
    }

    // =========================================
    // 9. GET EMAIL HISTORY BY RECIPIENT
    // =========================================

    @Override
    @Transactional(readOnly = true)
    public List<GmailSenderModel> getByRecipient(
            String email) {

        if (email == null || email.isBlank()) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Recipient email is required"
            );
        }

        return gmailRepository
            .findByRecipientEmailIgnoreCaseOrderByCreatedAtDesc(
                email.trim()
            )
            .stream()
            .map(this::toModel)
            .toList();
    }

    // =========================================
    // 10. GET SENT EMAIL COUNT
    // =========================================

    @Override
    @Transactional(readOnly = true)
    public long getMailCount(String email) {

        if (email == null || email.isBlank()) {
            return 0;
        }

        return gmailRepository
            .countByRecipientEmailIgnoreCaseAndStatus(
                email.trim(),
                "SENT"
            );
    }
}
