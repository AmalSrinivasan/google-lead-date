from pathlib import Path
b=Path('src/main/java/com/inetz/googlesheetleadsync')
def write(p,s): (b/p).write_text(s,encoding='utf8')
write('entity/LeadFieldOption.java','''package com.inetz.googlesheetleadsync.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

@Entity
@Table(name = "lead_field_options", uniqueConstraints = @UniqueConstraint(columnNames = {"field_name", "option_value"}))
@Getter @Setter
public class LeadFieldOption {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "field_name", nullable = false, length = 40)
    private String fieldName;
    @Column(name = "option_value", nullable = false, length = 255)
    private String value;
    @Column(nullable = false)
    private boolean active = true;
    @Column(nullable = false)
    private int displayOrder;
}
''')
write('repository/LeadFieldOptionRepository.java','''package com.inetz.googlesheetleadsync.repository;

import com.inetz.googlesheetleadsync.entity.LeadFieldOption;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface LeadFieldOptionRepository extends JpaRepository<LeadFieldOption, Long> {
    List<LeadFieldOption> findByFieldNameOrderByDisplayOrderAscIdAsc(String fieldName);
    Optional<LeadFieldOption> findByFieldNameAndValueIgnoreCase(String fieldName, String value);
}
''')
write('serviceimpl/LeadFieldOptionService.java','''package com.inetz.googlesheetleadsync.serviceimpl;

import com.inetz.googlesheetleadsync.entity.LeadFieldOption;
import com.inetz.googlesheetleadsync.repository.LeadFieldOptionRepository;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class LeadFieldOptionService {
    private static final Set<String> FIELDS = Set.of("programType", "domain", "duration", "leadSource", "leadStage", "learningMode", "status", "leadStageAtTime");
    private final LeadFieldOptionRepository options;
    public LeadFieldOptionService(LeadFieldOptionRepository options) { this.options = options; }
    public Set<String> fields() { return FIELDS; }
    public String field(String name) {
        if (!FIELDS.contains(name)) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown field: " + name);
        return name;
    }
    public List<LeadFieldOption> list(String name, boolean all) {
        return options.findByFieldNameOrderByDisplayOrderAscIdAsc(field(name)).stream()
            .filter(option -> all || option.isActive()).toList();
    }
    @Transactional
    public LeadFieldOption add(String name, String value, int order) {
        field(name);
        if (value == null || value.isBlank() || value.strip().length() > 255) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choice must contain 1 to 255 characters");
        String clean = value.strip();
        if (options.findByFieldNameAndValueIgnoreCase(name, clean).isPresent()) throw new ResponseStatusException(HttpStatus.CONFLICT, "Choice already exists. Reactivate it if needed.");
        LeadFieldOption option = new LeadFieldOption(); option.setFieldName(name); option.setValue(clean); option.setDisplayOrder(order);
        return options.saveAndFlush(option);
    }
    @Transactional
    public LeadFieldOption update(Long id, String value, Integer order, Boolean active) {
        LeadFieldOption option = options.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Choice not found"));
        if (value != null) {
            if (value.isBlank() || value.strip().length() > 255) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choice must contain 1 to 255 characters");
            String clean = value.strip();
            if (!option.getValue().equalsIgnoreCase(clean)) {
                if (options.findByFieldNameAndValueIgnoreCase(option.getFieldName(), clean).isPresent()) throw new ResponseStatusException(HttpStatus.CONFLICT, "Choice already exists");
                // Rename the choice only. Existing lead and follow-up text stays unchanged.
                option.setValue(clean);
            }
        }
        if (order != null) option.setDisplayOrder(order);
        if (active != null) option.setActive(active);
        return options.saveAndFlush(option);
    }
    public void validate(String field, String value, String oldValue) {
        if (value == null || value.isBlank()) return;
        field(field);
        if (oldValue != null && oldValue.equalsIgnoreCase(value.strip())) return;
        if (options.findByFieldNameAndValueIgnoreCase(field, value.strip()).filter(LeadFieldOption::isActive).isEmpty())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select an active choice for " + field);
    }
}
''')
write('controller/LeadFieldOptionController.java','''package com.inetz.googlesheetleadsync.controller;

import com.inetz.googlesheetleadsync.entity.LeadFieldOption;
import com.inetz.googlesheetleadsync.model.ApiResponse;
import com.inetz.googlesheetleadsync.serviceimpl.LeadFieldOptionService;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/lead-field-options")
public class LeadFieldOptionController {
    private final LeadFieldOptionService service;
    public LeadFieldOptionController(LeadFieldOptionService service) { this.service = service; }
    public record ChoiceRequest(String value, Integer displayOrder, Boolean active) {}
    @GetMapping("/fields")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','COUNSELLOR')")
    public ApiResponse<Set<String>> fields() { return ApiResponse.success("Available fields", service.fields()); }
    @GetMapping("/{field}")
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN','COUNSELLOR')")
    public ApiResponse<List<LeadFieldOption>> list(@PathVariable String field) { return ApiResponse.success("Active choices", service.list(field, false)); }
    @GetMapping("/{field}/all")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<List<LeadFieldOption>> all(@PathVariable String field) { return ApiResponse.success("All choices", service.list(field, true)); }
    @PostMapping("/{field}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<LeadFieldOption>> add(@PathVariable String field, @RequestBody ChoiceRequest body) {
        if (body == null) throw new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST, "Body required");
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success("Choice added", service.add(field, body.value(), body.displayOrder() == null ? 0 : body.displayOrder())));
    }
    @PatchMapping("/{id}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    public ApiResponse<LeadFieldOption> update(@PathVariable Long id, @RequestBody ChoiceRequest body) {
        if (body == null) throw new org.springframework.web.server.ResponseStatusException(HttpStatus.BAD_REQUEST, "Body required");
        return ApiResponse.success("Choice updated", service.update(id, body.value(), body.displayOrder(), body.active()));
    }
}
''')
