
package com.inetz.googlesheetleadsync.security;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.inetz.googlesheetleadsync.entity.Role;
import com.inetz.googlesheetleadsync.entity.User;
import com.inetz.googlesheetleadsync.repository.UserRepository;

import jakarta.persistence.EntityManager;

@Service("accessService")
public class AccessService {

    private final UserRepository users;
    private final EntityManager entityManager;

    public AccessService(
            UserRepository users,
            EntityManager entityManager) {

        this.users = users;
        this.entityManager = entityManager;
    }

    @Transactional(readOnly = true)
    public User currentUser() {

        Authentication authentication =
            SecurityContextHolder.getContext()
                .getAuthentication();

        if (authentication == null ||
            !(authentication.getPrincipal() instanceof Long id)) {

            throw new AccessDeniedException(
                "Authentication required"
            );
        }

        return users.findById(id)
            .filter(User::isActive)
            .orElseThrow(() ->
                new AccessDeniedException(
                    "User is inactive or unavailable"
                )
            );
    }

    public boolean isAdministrator() {

        Role role = currentUser().getRole();

        return role == Role.SUPER_ADMIN ||
               role == Role.ADMIN;
    }

    @Transactional(readOnly = true)
    public Long currentCounsellorId() {

        User user = currentUser();

        if (user.getRole() != Role.COUNSELLOR) {

            throw new AccessDeniedException(
                "Active counsellor account required"
            );
        }

        return user.getId();
    }

    public boolean canAccessCounsellor(Long id) {

        if (id == null) {
            return false;
        }

        return isAdministrator() ||
               id.equals(currentCounsellorId());
    }

    @Transactional(readOnly = true)
    public boolean canAccessLead(Long leadId) {

        if (leadId == null) {
            return false;
        }

        if (isAdministrator()) {
            return true;
        }

        Long count = entityManager.createQuery(
            """
            select count(l)
            from Lead l
            where l.id = :leadId
              and l.assignedCounsellor.id = :counsellorId
            """,
            Long.class
        )
        .setParameter("leadId", leadId)
        .setParameter("counsellorId", currentCounsellorId())
        .getSingleResult();

        return count > 0;
    }

    @Transactional(readOnly = true)
    public boolean canAccessFollowUp(Long followUpId) {

        if (followUpId == null) {
            return false;
        }

        if (isAdministrator()) {
            return true;
        }

        Long count = entityManager.createQuery(
            """
            select count(f)
            from LeadFollowUp f
            where f.id = :id
              and f.lead.assignedCounsellor.id = :counsellorId
            """,
            Long.class
        )
        .setParameter("id", followUpId)
        .setParameter("counsellorId", currentCounsellorId())
        .getSingleResult();

        return count > 0;
    }

    @Transactional(readOnly = true)
    public boolean canAccessEmail(Long emailId) {

        if (emailId == null) {
            return false;
        }

        if (isAdministrator()) {
            return true;
        }

        Long count = entityManager.createQuery(
            """
            select count(g)
            from GmailSender g
            left join g.followUp f
            left join f.lead followUpLead
            left join g.automaticLead automaticLead
            where g.id = :id
              and (followUpLead.assignedCounsellor.id = :counsellorId
                or automaticLead.assignedCounsellor.id = :counsellorId)
            """,
            Long.class
        )
        .setParameter("id", emailId)
        .setParameter("counsellorId", currentCounsellorId())
        .getSingleResult();

        return count > 0;
    }
}
