
package com.inetz.googlesheetleadsync.serviceimpl;

import com.inetz.googlesheetleadsync.entity.Counsellor;
import com.inetz.googlesheetleadsync.model.CounsellorModel;
import com.inetz.googlesheetleadsync.repository.*;
import com.inetz.googlesheetleadsync.service.CounsellorService;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class CounsellorServiceImpl implements CounsellorService {

    private final CounsellorRepository repository;
    private final LeadRepository leadRepository;
    private final LeadFollowUpRepository followUpRepository;

    public CounsellorServiceImpl(
            CounsellorRepository repository,
            LeadRepository leadRepository,
            LeadFollowUpRepository followUpRepository) {
        this.repository = repository;
        this.leadRepository = leadRepository;
        this.followUpRepository = followUpRepository;
    }

    private Counsellor find(Long id) {
        return repository.findById(id).orElseThrow(() ->
            new ResponseStatusException(
                HttpStatus.NOT_FOUND, "Counsellor not found"
            )
        );
    }

    private CounsellorModel toModel(Counsellor c) {

        CounsellorModel m = new CounsellorModel();

        m.setId(c.getId());
        m.setName(c.getName());
        m.setPhone(c.getPhone());
        m.setEmail(c.getEmail());
        m.setActive(c.isActive());
        m.setAutoAssignmentEnabled(c.isAutoAssignmentEnabled());
        m.setLastAssignedAt(c.getLastAssignedAt());
        m.setCreatedAt(c.getCreatedAt());
        m.setUpdatedAt(c.getUpdatedAt());

        return m;
    }

    private void checkDuplicates(
            CounsellorModel m, Long excludeId) {

        if (m.getPhone() != null) {

            boolean exists = excludeId == null
                ? repository.existsByPhone(m.getPhone())
                : repository.existsByPhoneAndIdNot(
                    m.getPhone(), excludeId
                );

            if (exists) {
                throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Counsellor phone already exists"
                );
            }
        }

        if (m.getEmail() != null) {

            boolean exists = excludeId == null
                ? repository.existsByEmail(m.getEmail())
                : repository.existsByEmailAndIdNot(
                    m.getEmail(), excludeId
                );

            if (exists) {
                throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Counsellor email already exists"
                );
            }
        }
    }

    @Override
    @Transactional
    public CounsellorModel createCounsellor(CounsellorModel m) {

        if (m.getName() == null || m.getName().isBlank()) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST, "Name required"
            );
        }

        checkDuplicates(m, null);

        Counsellor c = new Counsellor();

        c.setName(m.getName());
        c.setPhone(m.getPhone());
        c.setEmail(m.getEmail());

        c.setActive(m.getActive() == null || m.getActive());

        c.setAutoAssignmentEnabled(
            m.getAutoAssignmentEnabled() == null
                || m.getAutoAssignmentEnabled()
        );

        return toModel(repository.saveAndFlush(c));
    }

    @Override
    @Transactional(readOnly = true)
    public List<CounsellorModel> getAllCounsellors() {
        return repository.findAll()
            .stream().map(this::toModel).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public CounsellorModel getCounsellorById(Long id) {
        return toModel(find(id));
    }

    @Override
    @Transactional
    public CounsellorModel updateCounsellor(
            Long id, CounsellorModel m) {

        Counsellor c = find(id);

        checkDuplicates(m, id);

        if (m.getName() != null)
            c.setName(m.getName());

        if (m.getPhone() != null)
            c.setPhone(m.getPhone());

        if (m.getEmail() != null)
            c.setEmail(m.getEmail());

        if (m.getActive() != null)
            c.setActive(m.getActive());

        if (m.getAutoAssignmentEnabled() != null)
            c.setAutoAssignmentEnabled(
                m.getAutoAssignmentEnabled()
            );

        return toModel(repository.saveAndFlush(c));
    }

    @Override
    @Transactional
    public void deleteCounsellor(Long id) {

        Counsellor c = find(id);

        if (leadRepository.countByAssignedCounsellor_Id(id) > 0
            || followUpRepository
                .countByAssignedTo_IdOrCompletedBy_Id(id, id) > 0) {

            throw new ResponseStatusException(
                HttpStatus.CONFLICT,
                "Counsellor has lead or follow-up history"
            );
        }

        repository.delete(c);
    }
}
