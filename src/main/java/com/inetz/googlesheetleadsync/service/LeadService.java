
package com.inetz.googlesheetleadsync.service;

import org.springframework.data.domain.Pageable;
import java.util.List;
import java.util.Map;

import org.springframework.data.domain.Page;


import com.inetz.googlesheetleadsync.model.LeadModel;

public interface LeadService {

    String saveFromGoogleSheet(LeadModel model);

    LeadModel createLead(LeadModel model);
    List<LeadModel> getAllLeads();
    LeadModel getLeadById(Long id);
    Page<LeadModel> getHighPriorityLeads(Pageable pageable);
    LeadModel updateLead(Long id, LeadModel model);
    void deleteLead(Long id);

    LeadModel reassignLead(Long id, Long counsellorId);
    List<LeadModel> transferSelectedLeads(List<Long> leadIds, Long counsellorId);
    List<TransferDestination> getTransferDestinations();

    record TransferDestination(Long id, String name) {}

    List<LeadModel> getLeadsByCounsellor(Long counsellorId);
    List<LeadModel> getUnassignedLeads();

 // Get all leads with pagination
    Page<LeadModel> getAllLeads(Pageable pageable);

    // Get unassigned leads with pagination
    Page<LeadModel> getUnassignedLeads(Pageable pageable);

    // Get counsellor leads with pagination
    Page<LeadModel> getLeadsByCounsellor(
            Long counsellorId,
            Pageable pageable
    );



Map<String, Object> bulkTransferLeads(
        Long fromCounsellorId,
        List<Long> toCounsellorIds);

}
