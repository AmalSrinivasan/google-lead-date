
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
        "permissions", "counsellor"
    })
    Optional<User> findByEmailIgnoreCase(String email);

    @EntityGraph(attributePaths = {
        "permissions", "counsellor"
    })
    Optional<User> findById(Long id);

    @EntityGraph(attributePaths = {
        "permissions", "counsellor"
    })
    List<User> findByRole(Role role);

    boolean existsByEmailIgnoreCase(String email);

    boolean existsByCounsellor_Id(Long counsellorId);
}
