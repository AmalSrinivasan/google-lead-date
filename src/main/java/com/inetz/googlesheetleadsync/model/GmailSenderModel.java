package com.inetz.googlesheetleadsync.model;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
public class GmailSenderModel {

    private Long id;

    private Long followUpId;
    private Long leadId;
    private Long counsellorId;

    private String senderEmail;
    private String recipientEmail;

    private String subject;
    private String message;

    private List<String> attachmentNames = new ArrayList<>();

    private String status;
    private String errorMessage;

    private Long mailCount;

    private LocalDateTime createdAt;
    private LocalDateTime sentAt;
    private LocalDateTime scheduledAt;
    private Integer automaticStep;
    private Long emailTemplateId;
}
