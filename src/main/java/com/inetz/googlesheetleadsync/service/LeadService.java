
package com.inetz.googlesheetleadsync.service;

import com.inetz.googlesheetleadsync.model.LeadModel;
import java.util.List;

public interface LeadService {

    String saveFromGoogleSheet(LeadModel model);

    LeadModel createLead(LeadModel model);
    List<LeadModel> getAllLeads();
    LeadModel getLeadById(Long id);
    LeadModel updateLead(Long id, LeadModel model);
    void deleteLead(Long id);

    LeadModel reassignLead(Long id, Long counsellorId);

    List<LeadModel> getLeadsByCounsellor(Long counsellorId);
    List<LeadModel> getUnassignedLeads();



Map<String, Object> bulkTransferLeads(
        Long fromCounsellorId,
        List<Long> toCounsellorIds);

}
