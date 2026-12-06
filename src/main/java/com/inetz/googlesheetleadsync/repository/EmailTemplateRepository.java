package com.inetz.googlesheetleadsync.repository;

import com.inetz.googlesheetleadsync.entity.EmailTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface EmailTemplateRepository extends JpaRepository<EmailTemplate, Long> {
    List<EmailTemplate> findByScopeIdAndDeletedFalseOrderByStepNumber(long scopeId);

    Optional<EmailTemplate> findByScopeIdAndStepNumber(long scopeId, int stepNumber);

    @Query("""
        select t.id as id, t.sendAt as sendAt, t.delayMinDays as delayMinDays, t.delayMaxDays as delayMaxDays
        from EmailTemplate t
        where (t.scopeId = 0 or t.scopeId = :ownerId) and t.active = true and t.deleted = false
          and not exists (
              select g.id from GmailSender g
              where g.emailTemplate = t and lower(trim(g.recipientEmail)) = :recipient
          )
        """)
    List<Timing> findUnsentTimings(@Param("ownerId") Long ownerId, @Param("recipient") String recipient);

    interface Timing {
        Long getId();
        LocalDateTime getSendAt();
        int getDelayMinDays();
        int getDelayMaxDays();
    }
}
