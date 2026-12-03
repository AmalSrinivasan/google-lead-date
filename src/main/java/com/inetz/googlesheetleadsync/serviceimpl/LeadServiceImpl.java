
package com.inetz.googlesheetleadsync.serviceimpl;

import org.springframework.data.domain.Pageable;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.Page;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.inetz.googlesheetleadsync.entity.Counsellor;
import com.inetz.googlesheetleadsync.entity.Lead;
import com.inetz.googlesheetleadsync.entity.LeadFollowUp;
import com.inetz.googlesheetleadsync.model.LeadModel;
import com.inetz.googlesheetleadsync.repository.CounsellorRepository;
import com.inetz.googlesheetleadsync.repository.LeadFollowUpRepository;
import com.inetz.googlesheetleadsync.repository.LeadRepository;
import com.inetz.googlesheetleadsync.service.LeadService;

@Service
public class LeadServiceImpl implements LeadService {

    private final LeadRepository leadRepository;
    private final CounsellorRepository counsellorRepository;
    private final LeadFollowUpRepository followUpRepository;

    private static final DateTimeFormatter FORMAT =
        DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm:ss");

    public LeadServiceImpl(
            LeadRepository leadRepository,
            CounsellorRepository counsellorRepository,
            LeadFollowUpRepository followUpRepository) {

        this.leadRepository = leadRepository;
        this.counsellorRepository = counsellorRepository;
        this.followUpRepository = followUpRepository;
    }

    private LocalDateTime parseDate(String text) {
        if (text == null || text.isBlank()) {
            return LocalDateTime.now();
        }
        try {
            return LocalDateTime.parse(text, FORMAT);
        } catch (Exception e) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Date format must be dd-MM-yyyy HH:mm:ss"
            );
        }
    }

    private String normalizePhone(String phone) {
        if (phone == null || phone.isBlank()) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "Phone required"
            );
        }

        String value = phone.replaceAll("[^0-9]", "");

        if (value.length() == 12 && value.startsWith("91")) {
            value = value.substring(2);
        }

        if (!value.matches("[6-9][0-9]{9}")) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Enter a valid 10-digit Indian mobile number"
            );
        }

        return value;
    }

    private Lead findLead(Long id) {
        return leadRepository.findById(id).orElseThrow(() ->
            new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Lead not found"
            )
        );
    }

    private Lead toEntity(LeadModel model) {

        Lead lead = new Lead();

        lead.setLeadId(model.getLeadId());
        lead.setSpreadsheetId(model.getSpreadsheetId());
        lead.setSheetName(model.getSheetName());

        lead.setName(model.getName());
        lead.setPhone(normalizePhone(model.getPhone()));
        lead.setEmail(model.getEmail());
        lead.setCourse(model.getCourse());
        lead.setLeadCreatedAt(parseDate(model.getLeadCreatedAt()));

        lead.setCity(model.getCity());
        lead.setCollege(model.getCollege());
        lead.setQualification(model.getQualification());
        lead.setYearOfPassing(model.getYearOfPassing());

        lead.setLeadSource(
            model.getLeadSource() != null
                ? model.getLeadSource()
                : model.getSheetName()
        );

        lead.setLearningMode(model.getLearningMode());
        lead.setPrimaryCourse(
            model.getPrimaryCourse() != null
                ? model.getPrimaryCourse()
                : model.getCourse()
        );
        lead.setSecondaryCourse(model.getSecondaryCourse());

        lead.setLeadStage(
            model.getLeadStage() != null
                ? model.getLeadStage() : "NEW"
        );

        lead.setWhatsappConsent(
            Boolean.TRUE.equals(model.getWhatsappConsent())
        );
        lead.setEmailConsent(
            Boolean.TRUE.equals(model.getEmailConsent())
        );

        // Ignore client-supplied assignedTo.
        // Assignment is performed by the server.
        return lead;
    }

    private LeadModel toModel(Lead lead) {

        LeadModel model = new LeadModel();

        model.setId(lead.getId());
        model.setLeadId(lead.getLeadId());
        model.setSpreadsheetId(lead.getSpreadsheetId());
        model.setSheetName(lead.getSheetName());

        model.setName(lead.getName());
        model.setPhone(lead.getPhone());
        model.setEmail(lead.getEmail());
        model.setCourse(lead.getCourse());

        if (lead.getLeadCreatedAt() != null) {
            model.setLeadCreatedAt(
                lead.getLeadCreatedAt().format(FORMAT)
            );
        }

        model.setCity(lead.getCity());
        model.setCollege(lead.getCollege());
        model.setQualification(lead.getQualification());
        model.setYearOfPassing(lead.getYearOfPassing());

        model.setLeadSource(lead.getLeadSource());
        model.setLearningMode(lead.getLearningMode());
        model.setPrimaryCourse(lead.getPrimaryCourse());
        model.setSecondaryCourse(lead.getSecondaryCourse());

        model.setLeadStage(lead.getLeadStage());

        model.setAssignedTo(
            lead.getAssignedCounsellor() == null
                ? null
                : lead.getAssignedCounsellor().getId()
        );

        model.setWhatsappConsent(lead.getWhatsappConsent());
        model.setEmailConsent(lead.getEmailConsent());
        model.setCreatedAt(lead.getCreatedAt());
        model.setUpdatedAt(lead.getUpdatedAt());

        return model;
    }

    // Automatic assignment for new leads only
    private void autoAssign(Lead lead) {

        if (lead.getAssignedCounsellor() != null) {
            return;
        }

        List<Counsellor> available =
            counsellorRepository.lockEligibleCounsellors();

        if (available.isEmpty()) {
            return; // Remains unassigned
        }

        Counsellor selected = available.get(0);

        lead.setAssignedCounsellor(selected);
        selected.setLastAssignedAt(LocalDateTime.now());

        counsellorRepository.save(selected);
    }

    @Override
    @Transactional
    public String saveFromGoogleSheet(LeadModel model) {

        if (model.getLeadId() == null ||
            model.getLeadId().isBlank()) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "Lead ID required"
            );
        }

        if (leadRepository.existsByLeadId(model.getLeadId())) {
            return "ALREADY_EXISTS";
        }

        model.setPhone(normalizePhone(model.getPhone()));

        if (leadRepository.existsByPhone(model.getPhone())) {
            return "ALREADY_EXISTS";
        }

        Lead lead = toEntity(model);
        autoAssign(lead);

        leadRepository.saveAndFlush(lead);
        return "SAVED";
    }

    @Override
    @Transactional
    public LeadModel createLead(LeadModel model) {

        if (model.getLeadId() == null ||
            model.getLeadId().isBlank()) {
            model.setLeadId(UUID.randomUUID().toString());
        }

        if (leadRepository.existsByLeadId(model.getLeadId())) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT, "Lead ID already exists"
            );
        }

        model.setPhone(normalizePhone(model.getPhone()));

        if (leadRepository.existsByPhone(model.getPhone())) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT, "Phone already exists"
            );
        }

        Lead lead = toEntity(model);
        autoAssign(lead);

        return toModel(leadRepository.saveAndFlush(lead));
    }

    @Override
    @Transactional(readOnly = true)
    public List<LeadModel> getAllLeads() {
        return leadRepository.findAll()
            .stream().map(this::toModel).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public LeadModel getLeadById(Long id) {
        return toModel(findLead(id));
    }

    @Override
    @Transactional
    public LeadModel updateLead(Long id, LeadModel model) {

        Lead lead = findLead(id);

        if (model.getName() != null)
            lead.setName(model.getName());

        if (model.getPhone() != null) {
            String phone = normalizePhone(model.getPhone());

            if (leadRepository.existsByPhoneAndIdNot(phone, id)) {
                throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "Phone already exists"
                );
            }
            lead.setPhone(phone);
        }

        if (model.getEmail() != null)
            lead.setEmail(model.getEmail());

        if (model.getCourse() != null)
            lead.setCourse(model.getCourse());

        if (model.getCity() != null)
            lead.setCity(model.getCity());

        if (model.getCollege() != null)
            lead.setCollege(model.getCollege());

        if (model.getQualification() != null)
            lead.setQualification(model.getQualification());

        if (model.getYearOfPassing() != null)
            lead.setYearOfPassing(model.getYearOfPassing());

        if (model.getLeadSource() != null)
            lead.setLeadSource(model.getLeadSource());

        if (model.getLearningMode() != null)
            lead.setLearningMode(model.getLearningMode());

        if (model.getPrimaryCourse() != null)
            lead.setPrimaryCourse(model.getPrimaryCourse());

        if (model.getSecondaryCourse() != null)
            lead.setSecondaryCourse(model.getSecondaryCourse());

        if (model.getLeadStage() != null)
            lead.setLeadStage(model.getLeadStage());

        if (model.getWhatsappConsent() != null)
            lead.setWhatsappConsent(model.getWhatsappConsent());

        if (model.getEmailConsent() != null)
            lead.setEmailConsent(model.getEmailConsent());

        // Existing counsellor assignment is preserved.
        return toModel(leadRepository.saveAndFlush(lead));
    }

    @Override
    @Transactional
    public LeadModel reassignLead(
            Long id, Long counsellorId) {

        Lead lead = findLead(id);

        Counsellor target = counsellorRepository
            .findById(counsellorId)
            .orElseThrow(() ->
                new ResponseStatusException(
                    HttpStatus.NOT_FOUND, "Counsellor not found"
                )
            );

        if (!target.isActive()) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Destination counsellor is inactive"
            );
        }

        lead.setAssignedCounsellor(target);

        // Move pending follow-ups only.
        // Completed follow-ups retain their original counsellor.
        List<LeadFollowUp> pending = followUpRepository
            .findByLead_IdAndStatusIgnoreCase(id, "PENDING");

        for (LeadFollowUp followUp : pending) {
            followUp.setAssignedTo(target);
        }

        followUpRepository.saveAll(pending);

        return toModel(leadRepository.saveAndFlush(lead));
    }

    @Override
    @Transactional(readOnly = true)
    public List<LeadModel> getLeadsByCounsellor(
            Long counsellorId) {

        return leadRepository
            .findByAssignedCounsellor_Id(counsellorId)
            .stream().map(this::toModel).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<LeadModel> getUnassignedLeads() {

        return leadRepository
            .findByAssignedCounsellorIsNull()
            .stream().map(this::toModel).toList();
    }

    @Override
    @Transactional
    public void deleteLead(Long id) {

        Lead lead = findLead(id);

        if (followUpRepository.countByLead_Id(id) > 0) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Lead has follow-up history; deletion blocked"
            );
        }

        leadRepository.delete(lead);
    }



@Override
@Transactional
public Map<String, Object> bulkTransferLeads(
        Long fromCounsellorId,
        List<Long> toCounsellorIds) {

    // 1. Validate request
    if (fromCounsellorId == null ||
            toCounsellorIds == null ||
            toCounsellorIds.isEmpty()) {

        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Source and destination counsellor IDs are required"
        );
    }

    // 2. Validate leaving counsellor
    Counsellor fromCounsellor = counsellorRepository
        .findById(fromCounsellorId)
        .orElseThrow(() -> new ResponseStatusException(
            HttpStatus.NOT_FOUND,
            "Leaving counsellor not found"
        ));

    // 3. Validate destination IDs
    if (toCounsellorIds.stream().anyMatch(
            id -> id == null ||
                  id.equals(fromCounsellorId))) {

        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Invalid destination counsellor ID"
        );
    }

    if (toCounsellorIds.stream().distinct().count()
            != toCounsellorIds.size()) {

        throw new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            "Duplicate destination counsellor IDs are not allowed"
        );
    }

    // 4. Check destination counsellors are active
    List<Counsellor> destinations = new ArrayList<>();

    for (Long id : toCounsellorIds) {

        Counsellor counsellor = counsellorRepository
            .findById(id)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Destination counsellor not found: " + id
            ));

        if (!counsellor.isActive()) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Destination counsellor is inactive: " + id
            );
        }

        destinations.add(counsellor);
    }

    // 5. Fetch ALL assigned leads
    List<Lead> leads = leadRepository
        .findByAssignedCounsellor_IdOrderByIdAsc(
            fromCounsellor.getId()
        );

    // 6. Transfer leads (single or round-robin)
    int index = 0;

    for (Lead lead : leads) {

        Counsellor destination =
            destinations.get(index % destinations.size());

        lead.setAssignedCounsellor(destination);

        // Transfer pending follow-ups with the lead
        List<LeadFollowUp> followUps =
            followUpRepository
                .findByLead_IdOrderByCreatedAtDesc(
                    lead.getId()
                );

        for (LeadFollowUp followUp : followUps) {

            if ("PENDING".equalsIgnoreCase(
                    followUp.getStatus())) {

                followUp.setAssignedTo(destination);
            }
        }

        index++;
    }

    // 7. Save leads; managed follow-ups are
    // persisted through JPA dirty checking
    leadRepository.saveAllAndFlush(leads);

    // 8. Return response without lead count
    Map<String, Object> result = new LinkedHashMap<>();

    result.put("fromCounsellorId", fromCounsellorId);
    result.put("transferredToCounsellorIds", toCounsellorIds);

    return result;
}


//=========================================
//GET ALL LEADS WITH PAGINATION
//=========================================

@Override
@Transactional(readOnly = true)
public Page<LeadModel> getAllLeads(
     Pageable pageable) {

 return leadRepository
     .findAll(pageable)
     .map(this::toModel);
}

//=========================================
//GET UNASSIGNED LEADS WITH PAGINATION
//=========================================

@Override
@Transactional(readOnly = true)
public Page<LeadModel> getUnassignedLeads(
     Pageable pageable) {

 return leadRepository
     .findByAssignedCounsellorIsNull(pageable)
     .map(this::toModel);
}

//=========================================
//GET COUNSELLOR LEADS WITH PAGINATION
//=========================================

@Override
@Transactional(readOnly = true)
public Page<LeadModel> getLeadsByCounsellor(
     Long counsellorId,
     Pageable pageable) {

 return leadRepository
     .findByAssignedCounsellor_Id(
         counsellorId,
         pageable
     )
     .map(this::toModel);
}

}
