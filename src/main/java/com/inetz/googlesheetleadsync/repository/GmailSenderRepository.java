package com.inetz.googlesheetleadsync.repository;

import com.inetz.googlesheetleadsync.entity.GmailSender;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface GmailSenderRepository
        extends JpaRepository<GmailSender, Long> {

    boolean existsByFollowUp_Id(Long followUpId);

    @Query("""
        select count(g) > 0 from GmailSender g
        where g.emailTemplate.id = :templateId and lower(trim(g.recipientEmail)) = :recipient
        """)
    boolean hasTemplateAttempt(@Param("templateId") Long templateId, @Param("recipient") String recipient);

    long countByFollowUp_Lead_IdAndAutomaticStepIsNullAndStatus(Long leadId, String status);

    List<GmailSender> findAllByOrderByCreatedAtDesc();

    @Query("""
        select g from GmailSender g left join g.followUp f
        where g.automaticLead.id = :leadId or f.lead.id = :leadId
        order by g.createdAt desc
        """)
    List<GmailSender> findByLeadId(@Param("leadId") Long leadId);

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
