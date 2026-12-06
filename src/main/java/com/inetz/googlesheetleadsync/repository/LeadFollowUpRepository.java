
package com.inetz.googlesheetleadsync.repository;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.inetz.googlesheetleadsync.entity.LeadFollowUp;

import jakarta.persistence.LockModeType;

public interface LeadFollowUpRepository extends JpaRepository<LeadFollowUp, Long> {

	List<LeadFollowUp> findByLead_IdOrderByCreatedAtDesc(Long leadId);

	List<LeadFollowUp> findByAssignedTo_IdOrderByScheduledAtAsc(Long counsellorId);

	List<LeadFollowUp> findByLead_IdAndStatusIgnoreCase(Long leadId, String status);

	long countByAssignedTo_IdOrCompletedBy_Id(Long assignedToId, Long completedById);

	long countByLead_Id(Long leadId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT f FROM LeadFollowUp f WHERE f.id = :id")
	Optional<LeadFollowUp> lockById(@Param("id") Long id);

    @Query("select f.lead.id from LeadFollowUp f where f.id = :id")
    Optional<Long> findLeadIdByFollowUpId(@Param("id") Long id);

    @Query("""
        select f.id from LeadFollowUp f
        where f.id > :afterId and upper(f.status) = 'PENDING'
          and upper(f.type) = 'EMAIL'
          and f.lead.emailConsent = true and f.lead.email is not null
          and f.lead.automaticEmailSentCount < 7
          and f.assignedTo.active = true
          and f.assignedTo.id = f.lead.assignedCounsellor.id
          and (f.scheduledAt is null or f.scheduledAt <= :now)
          and not exists (select g.id from GmailSender g where g.followUp = f)
          and not exists (
              select earlier.id from LeadFollowUp earlier
              where earlier.lead = f.lead and earlier.id < f.id
                and upper(earlier.status) = 'PENDING' and upper(earlier.type) = 'EMAIL'
                and earlier.assignedTo = f.assignedTo
                and not exists (select previous.id from GmailSender previous where previous.followUp = earlier)
          )
          and not exists (
              select g.id from GmailSender g
              where g.automaticLeadId = f.lead.id
                and g.automaticStep = f.lead.automaticEmailSentCount + 1
          )
        order by f.id
        """)
    List<Long> findAutomaticEmailCandidates(
        @Param("afterId") long afterId, @Param("now") LocalDateTime now, Pageable page
    );

	//today followups
	List<LeadFollowUp> findByScheduledAtGreaterThanEqualAndScheduledAtLessThanAndStatusIgnoreCaseOrderByScheduledAtAsc(
			LocalDateTime start, LocalDateTime end, String status);

	List<LeadFollowUp> findByScheduledAtGreaterThanEqualAndScheduledAtLessThanAndStatusIgnoreCaseAndAssignedTo_IdOrderByScheduledAtAsc(
			LocalDateTime start, LocalDateTime end, String status, Long counsellorId);


    Page<LeadFollowUp> findByLead_IdOrderByCreatedAtDesc(Long leadId, Pageable pageable);
    Page<LeadFollowUp> findByAssignedTo_IdOrderByScheduledAtAsc(Long counsellorId, Pageable pageable);
    Page<LeadFollowUp> findByScheduledAtGreaterThanEqualAndScheduledAtLessThanAndStatusIgnoreCaseOrderByScheduledAtAsc(
        LocalDateTime start, LocalDateTime end, String status, Pageable pageable);
    Page<LeadFollowUp> findByScheduledAtGreaterThanEqualAndScheduledAtLessThanAndStatusIgnoreCaseAndAssignedTo_IdOrderByScheduledAtAsc(
        LocalDateTime start, LocalDateTime end, String status, Long counsellorId, Pageable pageable);
}
