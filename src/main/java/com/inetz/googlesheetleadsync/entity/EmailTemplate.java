package com.inetz.googlesheetleadsync.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

@Entity
@Table(name = "email_template", uniqueConstraints = @UniqueConstraint(
    name = "uk_email_template_scope_step", columnNames = {"scope_id", "step_number"}
))
@Getter
@Setter
public class EmailTemplate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Zero denotes the shared sequence. Other values are counsellor user IDs.
    @Column(nullable = false)
    private long scopeId;

    @Column(nullable = false)
    private int stepNumber;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String subject;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String body;

    private String imageFilename;
    private String imageContentType;

    @JsonIgnore
    @Lob
    @Column(columnDefinition = "MEDIUMBLOB")
    private byte[] imageData;

    private LocalDateTime sendAt;
    private int delayMinDays;
    private int delayMaxDays;
    private boolean active;

    @Column(nullable = false, columnDefinition = "boolean default false")
    private boolean deleted;

    private Long createdBy;
    private LocalDateTime updatedAt;
}
