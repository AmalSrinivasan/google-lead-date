package com.inetz.googlesheetleadsync.controller;

import com.inetz.googlesheetleadsync.entity.EmailTemplate;
import com.inetz.googlesheetleadsync.entity.Role;
import com.inetz.googlesheetleadsync.entity.User;
import com.inetz.googlesheetleadsync.model.ApiResponse;
import com.inetz.googlesheetleadsync.repository.EmailTemplateRepository;
import com.inetz.googlesheetleadsync.security.AccessService;
import com.inetz.googlesheetleadsync.utils.EmailImageAttachment;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.io.IOException;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;

@RestController
@RequestMapping("/api/email-templates")
@PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN') or (hasRole('COUNSELLOR') and hasAuthority('EMAIL_SEND'))")
public class EmailTemplateController {

    private final EmailTemplateRepository templates;
    private final AccessService access;

    public EmailTemplateController(EmailTemplateRepository templates, AccessService access) {
        this.templates = templates;
        this.access = access;
    }

    @GetMapping
    public ApiResponse<List<EmailTemplate>> list() {
        return ApiResponse.success(
            "Email templates retrieved",
            templates.findByScopeIdAndDeletedFalseOrderByStepNumber(scopeId(access.currentUser()))
        );
    }

    @PutMapping(path = "/{step}", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ApiResponse<EmailTemplate> save(@PathVariable int step, @Valid @RequestBody TemplateRequest request) {
        return saveTemplate(step, request, null);
    }

    @PutMapping(path = "/{step}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ApiResponse<EmailTemplate> saveWithAttachment(
            @PathVariable int step,
            @Valid @ModelAttribute TemplateRequest request,
            @RequestParam(name = "image", required = false) MultipartFile image,
            @RequestParam(name = "attachment", required = false) MultipartFile attachment) {
        if (image != null && attachment != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Upload one template attachment");
        }
        return saveTemplate(step, request, attachment == null ? image : attachment);
    }

    private ApiResponse<EmailTemplate> saveTemplate(int step, TemplateRequest request, MultipartFile attachment) {
        validateStep(step);
        if (request.delayMaxDays() < request.delayMinDays()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Maximum delay must be at least the minimum");
        }

        User user = access.currentUser();
        long scopeId = scopeId(user);
        EmailTemplate template = templates.findByScopeIdAndStepNumber(scopeId, step).orElseGet(() -> {
            EmailTemplate created = new EmailTemplate();
            created.setScopeId(scopeId);
            created.setStepNumber(step);
            created.setCreatedBy(user.getId());
            return created;
        });
        template.setName(request.name().trim());
        template.setSubject(request.subject().trim());
        template.setBody(request.body());
        template.setSendAt(request.sendAt());
        template.setDelayMinDays(request.delayMinDays());
        template.setDelayMaxDays(request.delayMaxDays());
        template.setActive(request.active());
        template.setDeleted(false);
        template.setUpdatedAt(LocalDateTime.now(ZoneId.of("Asia/Kolkata")));
        if (attachment != null) {
            saveAttachment(template, attachment);
        }
        return ApiResponse.success("Email template saved", templates.saveAndFlush(template));
    }

    private void saveAttachment(EmailTemplate template, MultipartFile file) {
        if (file.getSize() > 10 * 1024 * 1024) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Template attachment must be 10 MB or less");
        }
        String filename = EmailImageAttachment.filename(file);
        String contentType = EmailImageAttachment.contentType(filename);
        if (filename.toLowerCase(Locale.ROOT).endsWith(".pdf")) {
            EmailImageAttachment.validatePdf(file);
            contentType = MediaType.APPLICATION_PDF_VALUE;
        } else if (contentType != null) {
            EmailImageAttachment.validate(file, contentType);
        } else {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Template attachment must be PDF, JPG or PNG");
        }
        try {
            template.setImageData(file.getBytes());
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Could not read attachment", ex);
        }
        template.setImageFilename(filename);
        template.setImageContentType(contentType);
    }

    @DeleteMapping("/{step}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable int step) {
        validateStep(step);
        EmailTemplate template = templates.findByScopeIdAndStepNumber(scopeId(access.currentUser()), step)
            .filter(existing -> !existing.isDeleted())
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Email template not found"));
        template.setDeleted(true);
        template.setActive(false);
        template.setImageData(null);
        template.setImageFilename(null);
        template.setImageContentType(null);
        template.setUpdatedAt(LocalDateTime.now(ZoneId.of("Asia/Kolkata")));
        templates.saveAndFlush(template);
    }

    private void validateStep(int step) {
        if (step < 1 || step > 7) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Template step must be between 1 and 7");
        }
    }

    private long scopeId(User user) {
        return user.getRole() == Role.COUNSELLOR ? user.getId() : 0;
    }

    public record TemplateRequest(
        @NotBlank @Size(max = 255) String name,
        @NotBlank @Size(max = 255) String subject,
        @NotBlank @Size(max = 10000) String body,
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime sendAt,
        @Min(0) @Max(365) Integer delayMinDays,
        @Min(0) @Max(365) Integer delayMaxDays,
        @NotNull Boolean active
    ) {
        public TemplateRequest {
            delayMinDays = delayMinDays == null ? 0 : delayMinDays;
            delayMaxDays = delayMaxDays == null ? 0 : delayMaxDays;
        }
    }
}
