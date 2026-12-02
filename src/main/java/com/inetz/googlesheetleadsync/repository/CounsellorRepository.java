
package com.inetz.googlesheetleadsync.repository;

import com.inetz.googlesheetleadsync.entity.Counsellor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Lock;
import jakarta.persistence.LockModeType;
import java.util.List;

public interface CounsellorRepository
        extends JpaRepository<Counsellor, Long> {

    boolean existsByPhone(String phone);
    boolean existsByEmail(String email);

    boolean existsByPhoneAndIdNot(String phone, Long id);
    boolean existsByEmailAndIdNot(String email, Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT c FROM Counsellor c
        WHERE c.active = true
        AND c.autoAssignmentEnabled = true
        ORDER BY c.lastAssignedAt ASC, c.id ASC
        """)
    List<Counsellor> lockEligibleCounsellors();
}
