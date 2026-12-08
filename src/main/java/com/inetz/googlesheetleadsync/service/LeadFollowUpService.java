
package com.inetz.googlesheetleadsync.service;

import com.inetz.googlesheetleadsync.model.LeadFollowUpModel;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;


public interface LeadFollowUpService {

    LeadFollowUpModel create(LeadFollowUpModel model);

    List<LeadFollowUpModel> getAll();

    LeadFollowUpModel getById(Long id);

    List<LeadFollowUpModel> getByLead(Long leadId);

    List<LeadFollowUpModel> getByCounsellor(
        Long counsellorId
    );

    LeadFollowUpModel update(
        Long id, LeadFollowUpModel model
    );

    void delete(Long id);
    
    
    List<LeadFollowUpModel> getTodayScheduledFollowUps();
    Page<LeadFollowUpModel> getAll(Pageable pageable);
    Page<LeadFollowUpModel> getByLead(Long leadId, Pageable pageable);
    Page<LeadFollowUpModel> getByCounsellor(Long counsellorId, Pageable pageable);
    Page<LeadFollowUpModel> getTodayScheduledFollowUps(Pageable pageable);
    Page<LeadFollowUpModel> getFilteredFollowUps(String filter, Pageable pageable);
}
