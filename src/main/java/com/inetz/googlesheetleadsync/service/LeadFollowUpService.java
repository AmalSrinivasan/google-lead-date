
package com.inetz.googlesheetleadsync.service;

import com.inetz.googlesheetleadsync.model.LeadFollowUpModel;
import java.util.List;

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
}
