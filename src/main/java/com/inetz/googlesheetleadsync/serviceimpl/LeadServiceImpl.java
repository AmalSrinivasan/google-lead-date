
package com.inetz.googlesheetleadsync.serviceimpl;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.inetz.googlesheetleadsync.entity.User;
import com.inetz.googlesheetleadsync.entity.Lead;
import com.inetz.googlesheetleadsync.entity.LeadFollowUp;
import com.inetz.googlesheetleadsync.entity.Role;

import com.inetz.googlesheetleadsync.model.LeadModel;

import com.inetz.googlesheetleadsync.repository.UserRepository;
import com.inetz.googlesheetleadsync.repository.LeadFollowUpRepository;
import com.inetz.googlesheetleadsync.repository.LeadRepository;

import com.inetz.googlesheetleadsync.security.AccessService;
import com.inetz.googlesheetleadsync.service.LeadService;

@Service
public class LeadServiceImpl implements LeadService {

    private final LeadRepository leadRepository;
    private final UserRepository counsellorRepository;
    private final LeadFollowUpRepository followUpRepository;
    private final AccessService accessService;
    @org.springframework.beans.factory.annotation.Autowired
    private org.springframework.context.ApplicationEventPublisher events;
    private final LeadFieldOptionService fieldOptions;

    private static final DateTimeFormatter FORMAT =
        DateTimeFormatter.ofPattern("dd-MM-yyyy HH:mm:ss");

    public LeadServiceImpl(
            LeadRepository leadRepository,
            UserRepository counsellorRepository,
            LeadFollowUpRepository followUpRepository,
            AccessService accessService, LeadFieldOptionService fieldOptions) {

        this.leadRepository = leadRepository;
        this.counsellorRepository = counsellorRepository;
        this.followUpRepository = followUpRepository;
        this.accessService = accessService;
        this.fieldOptions = fieldOptions;
    }

    // =========================================
    // 1. DATE VALIDATION
    // =========================================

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

    // =========================================
    // 2. PHONE VALIDATION
    // =========================================

    private String normalizePhone(String phone) {

        if (phone == null || phone.isBlank()) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Phone required"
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

    // =========================================
    // 3. FIND LEAD
    // =========================================

    private Lead findLead(Long id) {

        return leadRepository.findById(id)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Lead not found"
            ));
    }

    // =========================================
    // 4. CHECK LEAD UPDATE ACCESS
    // =========================================

    private void checkLeadUpdateAccess(Lead lead) {

        User loggedInUser = accessService.currentUser();

        if (loggedInUser == null || !loggedInUser.isActive()) {
            throw new AccessDeniedException(
                "Active user account required"
            );
        }

        Role role = loggedInUser.getRole();

        // ADMIN and SUPER_ADMIN can update any lead.
        if (role == Role.SUPER_ADMIN ||
                role == Role.ADMIN) {
            return;
        }

        // Only COUNSELLOR may use the ownership rule.
        if (role != Role.COUNSELLOR) {
            throw new AccessDeniedException(
                "You are not authorized to update leads"
            );
        }

        // Read assignment from database, not request body.
        User assigned = lead.getAssignedCounsellor();

        if (assigned == null ||
                !assigned.getId().equals(
                    loggedInUser.getId()
                )) {

            throw new AccessDeniedException(
                "You cannot update another counsellor's lead"
            );
        }
    }

    // =========================================
    // 5. MODEL TO ENTITY
    // =========================================

    private Lead toEntity(LeadModel model) {

        Lead lead = new Lead();

        lead.setLeadId(model.getLeadId());
        lead.setSpreadsheetId(model.getSpreadsheetId());
        lead.setSheetName(model.getSheetName());

        lead.setName(model.getName());
        lead.setPhone(normalizePhone(model.getPhone()));
        lead.setEmail(model.getEmail());
        lead.setLeadCreatedAt(
            parseDate(model.getLeadCreatedAt())
        );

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

        lead.setDomain(model.getDomain());
        lead.setProgramType(model.getProgramType());
        lead.setDuration(model.getDuration());

        lead.setLeadStage(
            model.getLeadStage() != null
                ? model.getLeadStage()
                : "NEW"
        );

        lead.setWhatsappConsent(
            Boolean.TRUE.equals(model.getWhatsappConsent())
        );

        lead.setEmailConsent(
            Boolean.TRUE.equals(model.getEmailConsent())
        );

        // Assignment is performed by the server.
        return lead;
    }

    // =========================================
    // 6. ENTITY TO MODEL
    // =========================================

    private LeadModel toModel(Lead lead) {

        LeadModel model = new LeadModel();

        model.setId(lead.getId());
        model.setLeadId(lead.getLeadId());
        model.setSpreadsheetId(lead.getSpreadsheetId());
        model.setSheetName(lead.getSheetName());

        model.setName(lead.getName());
        model.setPhone(lead.getPhone());
        model.setEmail(lead.getEmail());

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
        model.setDomain(lead.getDomain());
        model.setProgramType(lead.getProgramType());
        model.setDuration(lead.getDuration());
        model.setAiRating(lead.getAiRating());
        model.setLeadStage(lead.getLeadStage());
        model.setActivityStatus(lead.getActivityStatus() == null ? "ACTIVE" : lead.getActivityStatus());

        model.setAssignedTo(
            lead.getAssignedCounsellor() == null
                ? null
                : lead.getAssignedCounsellor().getId()
        );

        model.setWhatsappConsent(lead.getWhatsappConsent());
        model.setEmailConsent(lead.getEmailConsent());
        model.setAutomaticEmailSentCount(lead.getAutomaticEmailSentCount());
        model.setManualEmailSentCount(lead.getManualEmailSentCount());
        model.setCreatedAt(lead.getCreatedAt());
        model.setUpdatedAt(lead.getUpdatedAt());

        return model;
    }

    // =========================================
    // 7. AUTOMATIC LEAD ASSIGNMENT
    // =========================================

    private void autoAssign(Lead lead) {

        if (lead.getAssignedCounsellor() != null) {
            return;
        }

        List<User> available = counsellorRepository.lockEligibleCounsellors();
        if (available.isEmpty()) {
            return;
        }

        User selected = available.stream()
            .filter(user -> matchesProgramType(lead.getProgramType(), user.getProgramType()))
            .findFirst()
            .orElse(available.get(0));
        assignAutomatically(lead, selected);
    }

    private boolean matchesProgramType(String first, String second) {
        return first != null && !first.isBlank() && second != null
            && first.strip().equalsIgnoreCase(second.strip());
    }

    private void reassignForProgramType(Lead lead) {
        String programType = lead.getProgramType();
        if (programType.isBlank()) {
            return;
        }
        User current = lead.getAssignedCounsellor();
        if (current != null && matchesProgramType(programType, current.getProgramType())) {
            return;
        }
        counsellorRepository.lockEligibleCounsellors().stream()
            .filter(user -> matchesProgramType(programType, user.getProgramType()))
            .findFirst()
            .ifPresent(user -> assignAutomatically(lead, user));
    }

    private void assignAutomatically(Lead lead, User selected) {
        if (lead.getId() == null) {
            lead.setAssignedCounsellor(selected);
        } else {
            moveLeadAndPendingFollowUps(lead, selected);
        }
        selected.setLastAssignedAt(LocalDateTime.now());
        counsellorRepository.save(selected);
    }

    // =========================================
    // 8. GOOGLE SHEET LEAD SYNC
    // =========================================

    @Override
    @Transactional
    public String saveFromGoogleSheet(LeadModel model) {

        if (model.getLeadId() == null ||
                model.getLeadId().isBlank()) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Lead ID required"
            );
        }

        if (leadRepository.existsByLeadId(model.getLeadId())) {
            return "ALREADY_EXISTS";
        }

        model.setPhone(normalizePhone(model.getPhone()));

        if (leadRepository.existsByPhone(model.getPhone())) {
            return "ALREADY_EXISTS";
        }

        saveNewLead(model);

        return "SAVED";
    }

    // =========================================
    // 9. CREATE LEAD
    // =========================================

    @Override
    @Transactional
    public LeadModel createLead(LeadModel model) {

        if (model.getLeadId() == null ||
                model.getLeadId().isBlank()) {
            model.setLeadId(UUID.randomUUID().toString());
        }

        if (leadRepository.existsByLeadId(model.getLeadId())) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Lead ID already exists"
            );
        }

        model.setPhone(normalizePhone(model.getPhone()));

        if (leadRepository.existsByPhone(model.getPhone())) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Phone already exists"
            );
        }

        User actor = accessService.currentUser();
        return toModel(saveNewLead(model, actor.getRole() == Role.COUNSELLOR ? actor : null));
    }

    private Lead saveNewLead(LeadModel model) {
        return saveNewLead(model, null);
    }

    private Lead saveNewLead(LeadModel model, User creator) {
        validateChoices(model, null);
        Lead lead = toEntity(model);
        if (creator != null) {
            lead.setAssignedCounsellor(creator);
        } else {
            autoAssign(lead);
        }
        return saveLeadWithFirstFollowUp(lead, null);
    }

    @Override
    @Transactional
    public ExcelImportResult importExcelLeads(List<ExcelLeadRow> rows, Long counsellorId) {
        User actor = accessService.currentUser();
        User target = actor.getRole() == Role.COUNSELLOR ? actor : transferDestination(counsellorId, actor);
        List<ExcelRowError> errors = new ArrayList<>();
        int imported = 0;
        for (ExcelLeadRow row : rows) {
            LeadModel model = row.lead();
            if (row.remarks() != null && row.remarks().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 65_535) {
                errors.add(new ExcelRowError(row.rowNumber(), "Remarks are too long to save"));
                continue;
            }
            try {
                validateExcelLead(model);
            } catch (ResponseStatusException ex) {
                errors.add(new ExcelRowError(row.rowNumber(), ex.getReason()));
                continue;
            }

            try { validateChoices(model, null); } catch (ResponseStatusException ex) { errors.add(new ExcelRowError(row.rowNumber(), ex.getReason())); continue; }
            Lead lead = toEntity(model);
            lead.setAssignedCounsellor(target);
            saveLeadWithFirstFollowUp(lead, row.remarks());
            imported++;
        }
        return new ExcelImportResult(target.getId(), imported, errors.size(), errors);
    }

    private void validateExcelLead(LeadModel model) {
        if (model.getName() == null || model.getName().isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Name is required");
        }
        if (model.getLeadId() == null || model.getLeadId().isBlank()) {
            model.setLeadId(UUID.randomUUID().toString());
        }
        if (java.util.stream.Stream.of(model.getName(), model.getEmail(), model.getDomain(),
                model.getProgramType(), model.getDuration(), model.getLeadSource(), model.getLeadId())
                .anyMatch(value -> value != null && value.length() > 255)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Lead fields must be 255 characters or less");
        }
        model.setPhone(normalizePhone(model.getPhone()));
        if (leadRepository.existsByLeadId(model.getLeadId()) || leadRepository.existsByPhone(model.getPhone())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Lead ID or phone already exists");
        }
    }

    private void validateChoices(LeadModel m, Lead previous) {
        fieldOptions.validate("programType", m.getProgramType(), previous == null ? null : previous.getProgramType());
        fieldOptions.validate("domain", m.getDomain(), previous == null ? null : previous.getDomain());
        fieldOptions.validate("duration", m.getDuration(), previous == null ? null : previous.getDuration());
        fieldOptions.validate("leadSource", m.getLeadSource() == null && previous == null ? m.getSheetName() : m.getLeadSource(), previous == null ? null : previous.getLeadSource());
        fieldOptions.validate("leadStage", m.getLeadStage() == null && previous == null ? "NEW" : m.getLeadStage(), previous == null ? null : previous.getLeadStage());
        fieldOptions.validate("learningMode", m.getLearningMode(), previous == null ? null : previous.getLearningMode());
    }

    private Lead saveLeadWithFirstFollowUp(Lead lead, String remarks) {
        Lead saved = leadRepository.saveAndFlush(lead);
        if (saved.getAssignedCounsellor() != null) {
            createFirstFollowUp(saved, remarks);
            if (events != null && remarks != null && !remarks.isBlank())
                events.publishEvent(new LeadRatingService.RemarksChanged(saved.getId()));
        }
        return saved;
    }

    // =========================================
    // 10. GET ALL LEADS
    // =========================================

    @Override
    @Transactional(readOnly = true)
    public List<LeadModel> getAllLeads() {

        return leadRepository.findAll()
            .stream()
            .map(this::toModel)
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<LeadModel> getHighPriorityLeads(Pageable pageable) {
        User actor = accessService.currentUser();
        Long ownerId = actor.getRole() == Role.COUNSELLOR ? actor.getId() : null;
        return leadRepository.findHighPriority(ownerId, pageable).map(this::toModel);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<LeadModel> getLeadsByMinimumRating(java.math.BigDecimal minimum, Pageable pageable) {
        User actor = accessService.currentUser();
        Long ownerId = actor.getRole() == Role.COUNSELLOR ? actor.getId() : null;
        return leadRepository.findByMinimumRating(ownerId, minimum, pageable).map(this::toModel);
    }

    // =========================================
    // 11. GET LEAD BY ID
    // =========================================

    @Override
    @Transactional(readOnly = true)
    public LeadModel getLeadById(Long id) {

        return toModel(findLead(id));
    }

    // =========================================
    // 12. UPDATE LEAD WITH OWNERSHIP CHECK
    // =========================================

    @Override
    @Transactional
    public LeadModel updateLead(
            Long id,
            LeadModel model) {

        Lead lead = lockLead(id);

        // SECURITY CHECK:
        // User can update only assigned leads.
        checkLeadUpdateAccess(lead);

        if (model == null) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Lead request body is required"
            );
        }

        validateChoices(model, lead);
        if (model.getName() != null)
            lead.setName(model.getName());

        if (model.getPhone() != null) {

            String phone = normalizePhone(model.getPhone());

            if (leadRepository.existsByPhoneAndIdNot(
                    phone, id)) {
                throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Phone already exists"
                );
            }

            lead.setPhone(phone);
        }

        if (model.getEmail() != null)
            lead.setEmail(model.getEmail());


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

        if (model.getDomain() != null)
            lead.setDomain(model.getDomain());

        if (model.getDuration() != null)
            lead.setDuration(model.getDuration());

        if (model.getProgramType() != null) {
            String previousProgramType = lead.getProgramType();
            lead.setProgramType(model.getProgramType().strip());
            if (!matchesProgramType(previousProgramType, lead.getProgramType())) {
                reassignForProgramType(lead);
            }
        }

        if (model.getLeadStage() != null)
            lead.setLeadStage(model.getLeadStage());

        if (model.getWhatsappConsent() != null)
            lead.setWhatsappConsent(model.getWhatsappConsent());

        if (model.getEmailConsent() != null)
            lead.setEmailConsent(model.getEmailConsent());

        return toModel(
            leadRepository.saveAndFlush(lead)
        );
    }

    // =========================================
    // 13. SINGLE LEAD REASSIGNMENT
    // =========================================

    @Override
    @Transactional
    public LeadModel reassignLead(
            Long id,
            Long counsellorId) {

        User actor = accessService.currentUser();
        Lead lead = lockTransferLead(id, actor);
        User target = transferDestination(counsellorId, actor);

        moveLeadAndPendingFollowUps(lead, target);
        return toModel(leadRepository.saveAndFlush(lead));
    }

    @Override
    @Transactional
    public List<LeadModel> transferSelectedLeads(List<Long> leadIds, Long counsellorId) {
        if (leadIds == null || leadIds.isEmpty() || leadIds.stream().anyMatch(id -> id == null || id <= 0)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select at least one valid lead ID");
        }
        User actor = accessService.currentUser();
        List<Lead> selected = leadIds.stream().distinct().sorted()
            .map(id -> lockTransferLead(id, actor))
            .toList();
        User target = transferDestination(counsellorId, actor);
        selected.forEach(lead -> moveLeadAndPendingFollowUps(lead, target));
        return leadRepository.saveAllAndFlush(selected).stream().map(this::toModel).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<TransferDestination> getTransferDestinations() {
        User actor = accessService.currentUser();
        return counsellorRepository.findByRole(Role.COUNSELLOR).stream()
            .filter(user -> user.isActive() && !user.getId().equals(actor.getId()))
            .sorted(java.util.Comparator.comparing(User::getName).thenComparing(User::getId))
            .map(user -> new TransferDestination(user.getId(), user.getName()))
            .toList();
    }

    private Lead lockTransferLead(Long id, User actor) {
        if (actor.getRole() != Role.COUNSELLOR) {
            return lockLead(id);
        }
        return leadRepository.lockById(id)
            .filter(lead -> lead.getAssignedCounsellor() != null
                && actor.getId().equals(lead.getAssignedCounsellor().getId()))
            .orElseThrow(() -> new AccessDeniedException("You can transfer only leads assigned to you"));
    }

    private User transferDestination(Long counsellorId, User actor) {
        if (counsellorId == null || counsellorId <= 0 || counsellorId.equals(actor.getId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select another counsellor");
        }
        User target = counsellorRepository.findByIdAndRole(counsellorId, Role.COUNSELLOR)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "User not found"
            ));

        if (!target.isActive()) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Destination counsellor is inactive"
            );
        }

        return target;
    }

    private Lead lockLead(Long id) {
        return leadRepository.lockById(id).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Lead not found")
        );
    }

    private void moveLeadAndPendingFollowUps(Lead lead, User target) {
        boolean wasUnassigned = lead.getAssignedCounsellor() == null;
        lead.setAssignedCounsellor(target);
        List<LeadFollowUp> pending = followUpRepository
            .findByLead_IdAndStatusIgnoreCase(
                lead.getId(),
                "PENDING"
            );

        for (LeadFollowUp followUp : pending) {
            followUp.setAssignedTo(target);
        }

        followUpRepository.saveAll(pending);
        if (wasUnassigned && followUpRepository.countByLead_Id(lead.getId()) == 0) {
            createFirstFollowUp(lead, null);
        }
    }

    private void createFirstFollowUp(Lead lead, String remarks) {
        LeadFollowUp followUp = new LeadFollowUp();
        followUp.setLead(lead);
        followUp.setAssignedTo(lead.getAssignedCounsellor());
        followUp.setLeadStageAtTime(lead.getLeadStage());
        followUp.setType("CALL");
        followUp.setStatus("PENDING");
        followUp.setRemarks(remarks);
        followUp.setScheduledAt(lead.getAssignedAt());
        followUpRepository.save(followUp);
    }

    // =========================================
    // 14. GET LEADS BY COUNSELLOR
    // =========================================

    @Override
    @Transactional(readOnly = true)
    public List<LeadModel> getLeadsByCounsellor(
            Long counsellorId) {

        return leadRepository
            .findByAssignedCounsellor_Id(counsellorId)
            .stream()
            .map(this::toModel)
            .toList();
    }

    // =========================================
    // 15. GET UNASSIGNED LEADS
    // =========================================

    @Override
    @Transactional(readOnly = true)
    public List<LeadModel> getUnassignedLeads() {

        return leadRepository
            .findByAssignedCounsellorIsNull()
            .stream()
            .map(this::toModel)
            .toList();
    }

    // =========================================
    // 16. DELETE LEAD
    // =========================================

    @Override
    @Transactional
    public void deleteLead(Long id) {

        Lead lead = lockLead(id);

        if (followUpRepository.countByLead_Id(id) > 0) {
            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Lead has follow-up history; deletion blocked"
            );
        }

        if (leadRepository.hasAutomaticEmailHistory(id)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Lead has automatic email history; deletion blocked");
        }

        leadRepository.delete(lead);
    }

    // =========================================
    // 17. BULK TRANSFER ALL LEADS
    // =========================================

    @Override
    @Transactional
    public Map<String, Object> bulkTransferLeads(
            Long fromCounsellorId,
            List<Long> toCounsellorIds) {

        if (fromCounsellorId == null ||
                toCounsellorIds == null ||
                toCounsellorIds.isEmpty()) {

            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Source and destination counsellor IDs are required"
            );
        }

        User fromCounsellor = counsellorRepository.findByIdAndRole(fromCounsellorId, Role.COUNSELLOR)
            .orElseThrow(() -> new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "Leaving counsellor not found"
            ));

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

        List<User> destinations = new ArrayList<>();

        for (Long id : toCounsellorIds) {

            User counsellor = counsellorRepository.findByIdAndRole(id, Role.COUNSELLOR)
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

        List<Lead> leads = leadRepository
            .findByAssignedCounsellor_IdOrderByIdAsc(
                fromCounsellor.getId()
            );

        int index = 0;

        for (Lead lead : leads) {

            User destination =
                destinations.get(index % destinations.size());

            lead.setAssignedCounsellor(destination);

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

        leadRepository.saveAllAndFlush(leads);

        Map<String, Object> result = new LinkedHashMap<>();

        result.put("fromCounsellorId", fromCounsellorId);
        result.put(
            "transferredToCounsellorIds",
            toCounsellorIds
        );

        return result;
    }

    // =========================================
    // 18. GET ALL LEADS WITH PAGINATION
    // =========================================

    @Override
    @Transactional(readOnly = true)
    public Page<LeadModel> getAllLeads(
            Pageable pageable) {

        return leadRepository
            .findAll(pageable)
            .map(this::toModel);
    }

    // =========================================
    // 19. GET UNASSIGNED LEADS WITH PAGINATION
    // =========================================

    @Override
    @Transactional(readOnly = true)
    public Page<LeadModel> getUnassignedLeads(
            Pageable pageable) {

        return leadRepository
            .findByAssignedCounsellorIsNull(pageable)
            .map(this::toModel);
    }

    // =========================================
    // 20. COUNSELLOR LEADS WITH PAGINATION
    // =========================================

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
