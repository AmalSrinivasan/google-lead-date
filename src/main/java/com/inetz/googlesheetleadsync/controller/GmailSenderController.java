
package com.inetz.googlesheetleadsync.controller;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import com.inetz.googlesheetleadsync.model.ApiResponse;
import com.inetz.googlesheetleadsync.model.GmailSenderModel;
import com.inetz.googlesheetleadsync.service.GmailSenderService;

@RestController
@RequestMapping("/api/gmail-sender")
public class GmailSenderController {

    private final GmailSenderService service;

    public GmailSenderController(GmailSenderService service) {
        this.service = service;
    }

    // =========================================
    // 1. SEND SINGLE / MULTIPLE / RANGE EMAILS
    // =========================================

    @PostMapping(
        value = "/send",
        consumes = MediaType.MULTIPART_FORM_DATA_VALUE
    )
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN') or (hasRole('COUNSELLOR') and hasAuthority('EMAIL_SEND'))")
    public ResponseEntity<ApiResponse<Map<String, Object>>> sendEmails(
            @RequestParam String followUpIds,
            @RequestParam String subject,
            @RequestParam String message,
            @RequestParam(
                value = "attachments",
                required = false
            ) MultipartFile[] attachments) {

        if (subject == null || subject.isBlank()
                || message == null || message.isBlank()) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Subject and message are required"
            );
        }

        List<Long> ids = parseFollowUpIds(followUpIds);

        List<Map<String, Object>> results = new ArrayList<>();

        boolean allSuccessful = true;

        for (Long followUpId : ids) {

            Map<String, Object> item = new LinkedHashMap<>();
            item.put("followUpId", followUpId);

            try {

                // Existing service sends the email and
                // stores GmailSender history for this ID.

                GmailSenderModel saved = service.sendEmail(
                    followUpId,
                    subject,
                    message,
                    attachments
                );

                boolean sent = saved != null
                    && "SENT".equalsIgnoreCase(saved.getStatus());

                item.put("status", sent ? "SENT" : "FAILED");
                item.put("success", sent);

                if (saved != null) {
                    item.put("emailHistory", saved);
                }

                if (!sent) {
                    allSuccessful = false;
                }

            } catch (Exception ex) {

                allSuccessful = false;

                item.put("status", "FAILED");
                item.put("success", false);

                // Do not expose SMTP or internal errors.
                if (ex instanceof ResponseStatusException rse) {
                    item.put(
                        "error",
                        rse.getReason() == null
                            ? "Unable to process follow-up"
                            : rse.getReason()
                    );
                } else {
                    item.put(
                        "error",
                        "Unable to send email for this follow-up"
                    );
                }
            }

            results.add(item);
        }

        Map<String, Object> data = new LinkedHashMap<>();

        data.put("followUpIds", ids);
        data.put("results", results);

        String responseMessage = allSuccessful
            ? "Emails sent and history saved successfully"
            : "Email processing completed with some failures";

        ApiResponse<Map<String, Object>> response =
            new ApiResponse<>(
                allSuccessful,
                responseMessage,
                data,
                LocalDateTime.now(
                    ZoneId.of("Asia/Kolkata")
                )
            );

        return ResponseEntity.ok(response);
    }

    // =========================================
    // 2. PARSE FOLLOW-UP ID INPUT
    // 1 / 1-5 / 1,3,5 / 1-5,8,10-12
    // =========================================

    private List<Long> parseFollowUpIds(String input) {

        if (input == null || input.isBlank()) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Follow-up IDs are required"
            );
        }

        Set<Long> ids = new LinkedHashSet<>();

        try {

            for (String part : input.split(",", -1)) {

                String value = part.trim();

                if (value.matches("\\d+")) {

                    ids.add(Long.parseLong(value));

                } else if (
                    value.matches("\\d+\\s*-\\s*\\d+")
                ) {

                    String[] range = value.split("-");

                    long start = Long.parseLong(range[0].trim());
                    long end = Long.parseLong(range[1].trim());

                    if (start <= 0 || end < start
                            || end - start >= 100) {
                        throw new IllegalArgumentException();
                    }

                    for (long id = start; id <= end; id++) {
                        ids.add(id);
                    }

                } else {
                    throw new IllegalArgumentException();
                }

                if (ids.size() > 100) {
                    throw new IllegalArgumentException();
                }
            }

            if (ids.isEmpty()
                    || ids.stream().anyMatch(id -> id <= 0)) {
                throw new IllegalArgumentException();
            }

        } catch (NumberFormatException ex) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Invalid follow-up ID number"
            );

        } catch (IllegalArgumentException ex) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Invalid follow-up IDs. Use 1-5 or 1,3,5 (maximum 100)"
            );
        }

        return new ArrayList<>(ids);
    }

    // =========================================
    // 3. GET ALL EMAIL RECORDS
    // =========================================

    @GetMapping
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public ResponseEntity<ApiResponse<List<GmailSenderModel>>> getAll() {

        return ResponseEntity.ok(
            ApiResponse.success(
                "Email records fetched successfully",
                service.getAll()
            )
        );
    }

    // =========================================
    // 4. GET EMAIL BY ID
    // =========================================

    @GetMapping("/{id}")
    @PreAuthorize(
        "hasAnyRole('SUPER_ADMIN','ADMIN') or " +
        "(hasAuthority('EMAIL_VIEW') and " +
        "@accessService.canAccessEmail(#p0))"
    )
    public ResponseEntity<ApiResponse<GmailSenderModel>> getById(
            @PathVariable Long id) {

        return ResponseEntity.ok(
            ApiResponse.success(
                "Email record fetched successfully",
                service.getById(id)
            )
        );
    }

    // =========================================
    // 5. GET EMAILS BY LEAD ID
    // =========================================

    @GetMapping("/lead/{leadId}")
    @PreAuthorize(
        "hasAnyRole('SUPER_ADMIN','ADMIN') or " +
        "(hasAuthority('EMAIL_VIEW') and " +
        "@accessService.canAccessLead(#p0))"
    )
    public ResponseEntity<ApiResponse<List<GmailSenderModel>>> getByLead(
            @PathVariable Long leadId) {

        return ResponseEntity.ok(
            ApiResponse.success(
                "Lead email records fetched successfully",
                service.getByLead(leadId)
            )
        );
    }

    // =========================================
    // 6. GET EMAILS BY FOLLOW-UP ID
    // =========================================

    @GetMapping("/follow-up/{followUpId}")
    @PreAuthorize(
        "hasAnyRole('SUPER_ADMIN','ADMIN') or " +
        "(hasAuthority('EMAIL_VIEW') and " +
        "@accessService.canAccessFollowUp(#p0))"
    )
    public ResponseEntity<ApiResponse<List<GmailSenderModel>>> getByFollowUp(
            @PathVariable Long followUpId) {

        return ResponseEntity.ok(
            ApiResponse.success(
                "Follow-up email records fetched successfully",
                service.getByFollowUp(followUpId)
            )
        );
    }

    // =========================================
    // 7. GET EMAILS BY RECIPIENT
    // =========================================

    @GetMapping("/recipient")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public ResponseEntity<ApiResponse<List<GmailSenderModel>>> getByRecipient(
            @RequestParam String email) {

        return ResponseEntity.ok(
            ApiResponse.success(
                "Recipient email records fetched successfully",
                service.getByRecipient(email)
            )
        );
    }

    // =========================================
    // 8. GET EMAIL COUNT BY RECIPIENT
    // =========================================

    @GetMapping("/count")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public ResponseEntity<ApiResponse<Map<String, Object>>> getMailCount(
            @RequestParam String email) {

        Map<String, Object> result = Map.of(
            "recipientEmail", email,
            "mailCount", service.getMailCount(email)
        );

        return ResponseEntity.ok(
            ApiResponse.success(
                "Email count fetched successfully",
                result
            )
        );
    }
}
