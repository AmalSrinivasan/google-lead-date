
package com.inetz.googlesheetleadsync.repository;

import org.springframework.data.domain.Pageable;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.inetz.googlesheetleadsync.entity.Lead;
import jakarta.persistence.LockModeType;

public interface LeadRepository extends JpaRepository<Lead, Long> {

    Optional<Lead> findByLeadId(String leadId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select l from Lead l where l.id = :id")
    Optional<Lead> lockById(@Param("id") Long id);

    @Query("select l.id from Lead l where l.id > :afterId order by l.id")
    java.util.List<Long> findIdsAfter(@Param("afterId") Long afterId, Pageable pageable);

    @Query("""
        select l from Lead l left join l.assignedCounsellor owner
        where l.aiRating > 7 and (:ownerId is null or owner.id = :ownerId)
        order by l.aiRating desc, l.id asc
        """)
    Page<Lead> findHighPriority(@Param("ownerId") Long ownerId, Pageable pageable);

    @Query("""
        select l from Lead l left join l.assignedCounsellor owner
        where l.aiRating >= :minimum and (:ownerId is null or owner.id = :ownerId)
        order by l.aiRating desc, l.id asc
        """)
    Page<Lead> findByMinimumRating(@Param("ownerId") Long ownerId, @Param("minimum") java.math.BigDecimal minimum, Pageable pageable);

    @Query("""
        select l.id from Lead l
        where l.id > :afterId and l.emailConsent = true and l.email is not null
          and l.assignedCounsellor.active = true
        order by l.id
        """)
    List<Long> findAutomaticEmailCandidates(@Param("afterId") long afterId, Pageable pageable);

    @Query("select count(g) > 0 from GmailSender g where g.automaticLead.id = :leadId")
    boolean hasAutomaticEmailHistory(@Param("leadId") Long leadId);

    boolean existsByLeadId(String leadId);
    boolean existsByPhone(String phone);
    boolean existsByPhoneAndIdNot(String phone, Long id);

    List<Lead> findByAssignedCounsellor_Id(Long counsellorId);
    List<Lead> findByAssignedCounsellorIsNull();

    long countByAssignedCounsellor_Id(Long counsellorId);
    
    
    



List<Lead> findByAssignedCounsellor_IdOrderByIdAsc(
        Long counsellorId);


//Pagination - Get leads by counsellor
Page<Lead> findByAssignedCounsellor_Id(
     Long counsellorId,
     Pageable pageable
);

//Pagination - Get unassigned leads
Page<Lead> findByAssignedCounsellorIsNull(
     Pageable pageable
);



}
