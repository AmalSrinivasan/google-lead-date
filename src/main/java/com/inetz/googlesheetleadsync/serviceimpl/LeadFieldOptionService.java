package com.inetz.googlesheetleadsync.serviceimpl;

import com.inetz.googlesheetleadsync.entity.LeadFieldOption;
import com.inetz.googlesheetleadsync.repository.LeadFieldOptionRepository;
import java.util.List;
import java.util.Map;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.jdbc.core.JdbcTemplate;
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
    @Bean
    ApplicationRunner initializeLeadChoices(JdbcTemplate jdbc) {
        return args -> {
            Map<String, List<String>> defaults = Map.of(
                "programType", List.of("Course", "Internship", "Certificate"),
                "leadStage", List.of("NEW"),
                "status", List.of("PENDING", "COMPLETED", "CANCELLED"),
                "leadStageAtTime", List.of("NEW"));
            defaults.forEach((name, values) -> values.forEach(value -> seed(name, value)));
            Map<String, String> columns = Map.of(
                "programType", "program_type", "domain", "domain", "duration", "duration",
                "leadSource", "lead_source", "leadStage", "lead_stage", "learningMode", "learning_mode");
            columns.forEach((name, column) -> jdbc.queryForList(
                "select distinct `" + column + "` from leads where `" + column + "` is not null and trim(`" + column + "`) <> ''", String.class)
                .forEach(value -> seed(name, value)));
            jdbc.queryForList("select distinct lead_stage from leads where lead_stage is not null and trim(lead_stage) <> ''", String.class)
                .forEach(value -> seed("leadStageAtTime", value));
            jdbc.queryForList("select distinct lead_stage_at_time from lead_follow_up where lead_stage_at_time is not null and trim(lead_stage_at_time) <> ''", String.class)
                .forEach(value -> seed("leadStageAtTime", value));
        };
    }
    private void seed(String field, String value) {
        if (options.findByFieldNameAndValueIgnoreCase(field, value).isEmpty()) add(field, value, 0);
    }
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
        if (active != null) {
            if (!active && option.getFieldName().equals("status") && Set.of("PENDING", "COMPLETED", "CANCELLED").contains(option.getValue().toUpperCase()))
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Core follow-up statuses must stay active");
            option.setActive(active);
        }
        return options.saveAndFlush(option);
    }
    public void validate(String field, String value, String oldValue) {
        if (value == null || value.isBlank()) return;
        field(field);
        if (oldValue != null && oldValue.equalsIgnoreCase(value.strip())) return;
        if (options.findByFieldNameAndValueIgnoreCase(field, value.strip()).filter(LeadFieldOption::isActive).isEmpty())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Select an active choice for " + field);
    }

    @Transactional
    public void deactivate(Long id) {
        update(id, null, null, false);
    }
}
