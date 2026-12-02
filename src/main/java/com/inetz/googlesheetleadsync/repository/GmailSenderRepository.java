package com.inetz.googlesheetleadsync.repository;

import com.inetz.googlesheetleadsync.entity.GmailSender;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface GmailSenderRepository
        extends JpaRepository<GmailSender, Long> {

    boolean existsByFollowUp_Id(Long followUpId);

    List<GmailSender> findAllByOrderByCreatedAtDesc();

    List<GmailSender>
        findByFollowUp_Lead_IdOrderByCreatedAtDesc(
            Long leadId
        );

    List<GmailSender>
        findByFollowUp_IdOrderByCreatedAtDesc(
            Long followUpId
        );

    List<GmailSender>
        findByRecipientEmailIgnoreCaseOrderByCreatedAtDesc(
            String recipientEmail
        );

    long countByRecipientEmailIgnoreCaseAndStatus(
        String recipientEmail,
        String status
    );
}