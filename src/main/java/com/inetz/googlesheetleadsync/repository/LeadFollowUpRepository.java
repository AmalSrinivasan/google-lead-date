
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

    @Query("""
        select f from LeadFollowUp f
        where f.lead.id = :leadId and upper(f.status) = 'COMPLETED'
          and f.completedAt is not null
        order by f.completedAt asc, f.id asc
        """)
    List<LeadFollowUp> findCompletedForActivity(@Param("leadId") Long leadId);

    @Query("""
        select f from LeadFollowUp f where f.lead.id = :leadId
          and f.remarks is not null and trim(f.remarks) <> ''
        order by f.createdAt desc, f.id desc
        """)
    List<LeadFollowUp> findLatestWithRemarks(@Param("leadId") Long leadId, Pageable pageable);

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
        select f from LeadFollowUp f
        where upper(f.status) = :status
          and (:ownerId is null or f.assignedTo.id = :ownerId)
          and (:before is null or f.scheduledAt < :before)
          and (:fromDate is null or f.scheduledAt >= :fromDate)
        """)
    Page<LeadFollowUp> findForTab(@Param("status") String status, @Param("ownerId") Long ownerId,
        @Param("before") LocalDateTime before, @Param("fromDate") LocalDateTime fromDate, Pageable pageable);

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
