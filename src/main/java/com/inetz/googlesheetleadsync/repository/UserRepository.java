
package com.inetz.googlesheetleadsync.repository;

import java.util.Optional;
import java.util.List;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import com.inetz.googlesheetleadsync.entity.Role;
import com.inetz.googlesheetleadsync.entity.User;

public interface UserRepository
        extends JpaRepository<User, Long> {

    @EntityGraph(attributePaths = {
        "permissions"
    })
    Optional<User> findByEmailIgnoreCase(String email);

    @EntityGraph(attributePaths = {
        "permissions"
    })
    Optional<User> findById(Long id);

    @EntityGraph(attributePaths = {
        "permissions"
    })
    List<User> findByRole(Role role);

    boolean existsByEmailIgnoreCase(String email);


    Optional<User> findByIdAndRole(Long id, Role role);
    boolean existsByPhone(String phone);
    boolean existsByPhoneAndIdNot(String phone, Long id);
    boolean existsByEmailAndIdNot(String email, Long id);
    boolean existsByEmail(String email);

    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @org.springframework.data.jpa.repository.Query("SELECT u FROM User u WHERE u.role = com.inetz.googlesheetleadsync.entity.Role.COUNSELLOR AND u.active = true AND u.autoAssignmentEnabled = true ORDER BY u.lastAssignedAt ASC, u.id ASC")
    List<User> lockEligibleCounsellors();
}
