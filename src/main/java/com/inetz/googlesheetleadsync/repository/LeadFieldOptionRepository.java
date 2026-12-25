package com.inetz.googlesheetleadsync.repository;

import com.inetz.googlesheetleadsync.entity.LeadFieldOption;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface LeadFieldOptionRepository extends JpaRepository<LeadFieldOption, Long> {
    List<LeadFieldOption> findByFieldNameOrderByDisplayOrderAscIdAsc(String fieldName);
    Optional<LeadFieldOption> findByFieldNameAndValueIgnoreCase(String fieldName, String value);
}
