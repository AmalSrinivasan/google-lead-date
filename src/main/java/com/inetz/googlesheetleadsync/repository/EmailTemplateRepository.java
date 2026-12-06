package com.inetz.googlesheetleadsync.repository;

import com.inetz.googlesheetleadsync.entity.EmailTemplate;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface EmailTemplateRepository extends JpaRepository<EmailTemplate, Long> {
    List<EmailTemplate> findByScopeIdAndDeletedFalseOrderByStepNumber(long scopeId);

    Optional<EmailTemplate> findByScopeIdAndStepNumber(long scopeId, int stepNumber);
}
