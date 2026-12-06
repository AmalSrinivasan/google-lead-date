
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

    boolean existsByLeadId(String leadId);
    boolean existsByPhone(String phone);
    boolean existsByPhoneAndIdNot(String phone, Long id);

    List<Lead> findByAssignedCounsellor_Id(Long counsellorId);
    List<Lead> findByAssignedCounsellorIsNull();

    long countByAssignedCounsellor_Id(Long counsellorId);
    
    
    
    //ai related
    List<Lead> findTop50ByCourseContainingIgnoreCase(String course);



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
