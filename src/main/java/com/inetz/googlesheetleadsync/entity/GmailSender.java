package com.inetz.googlesheetleadsync.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(
    name = "gmail_sender",
    uniqueConstraints = @UniqueConstraint(
        name = "uk_gmail_template_recipient",
        columnNames = {"email_template_id", "automatic_recipient"}
    ),
    indexes = {
        @Index(
            name = "idx_gmail_recipient_status",
            columnList = "recipient_email,status"
        )
    }
)
@Getter
@Setter
public class GmailSender {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // One record per Email follow-up.
    // Different follow-ups for the same lead are allowed.
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(
        name = "follow_up_id",
        unique = true
    )
    private LeadFollowUp followUp;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "automatic_lead_id")
    private Lead automaticLead;

    private Long automaticCounsellorId;
    private String automaticRecipient;

    // Retained for existing send history.
    private Integer automaticStep;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "email_template_id")
    private EmailTemplate emailTemplate;

    private LocalDateTime scheduledAt;

    @Column(name = "sender_email", nullable = false)
    private String senderEmail;

    @Column(name = "recipient_email", nullable = false)
    private String recipientEmail;

    @Column(nullable = false)
    private String subject;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String message;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "attachment_names", columnDefinition = "json")
    private List<String> attachmentNames = new ArrayList<>();

    @Column(nullable = false, length = 20)
    private String status = "PROCESSING";

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "sent_at")
    private LocalDateTime sentAt;

    @PrePersist
    public void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
