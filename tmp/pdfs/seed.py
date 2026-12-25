from pathlib import Path
p=Path('src/main/java/com/inetz/googlesheetleadsync/serviceimpl/LeadFieldOptionService.java');s=p.read_text();s=s.replace('import java.util.List;','import java.util.List;\nimport java.util.Map;\nimport org.springframework.boot.ApplicationRunner;\nimport org.springframework.context.annotation.Bean;\nimport org.springframework.jdbc.core.JdbcTemplate;')
s=s.replace('    public Set<String> fields() { return FIELDS; }','''    public Set<String> fields() { return FIELDS; }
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
            jdbc.queryForList("select distinct lead_stage_at_time from lead_follow_up where lead_stage_at_time is not null and trim(lead_stage_at_time) <> ''", String.class)
                .forEach(value -> seed("leadStageAtTime", value));
        };
    }
    private void seed(String field, String value) {
        if (options.findByFieldNameAndValueIgnoreCase(field, value).isEmpty()) add(field, value, 0);
    }''')
s=s.replace('        if (active != null) option.setActive(active);','        if (active != null) {\n            if (!active && option.getFieldName().equals("status") && Set.of("PENDING", "COMPLETED", "CANCELLED").contains(option.getValue().toUpperCase()))\n                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Core follow-up statuses must stay active");\n            option.setActive(active);\n        }')
p.write_text(s)
p=Path('src/test/java/com/inetz/googlesheetleadsync/UserAccountFlowTests.java');s=p.read_text();import re
s=re.sub(r'new LeadServiceImpl\(([^;]*?)\)',lambda m:m.group(0),s)
s=s.replace('new LeadServiceImpl(leads, users, followUps, access)','new LeadServiceImpl(leads, users, followUps, access, mock(com.inetz.googlesheetleadsync.serviceimpl.LeadFieldOptionService.class))').replace('new LeadServiceImpl(leads, users, followUps, mock(AccessService.class))','new LeadServiceImpl(leads, users, followUps, mock(AccessService.class), mock(com.inetz.googlesheetleadsync.serviceimpl.LeadFieldOptionService.class))').replace('new LeadFollowUpServiceImpl(followUps, leads, mock(UserRepository.class), access)','new LeadFollowUpServiceImpl(followUps, leads, mock(UserRepository.class), access, mock(com.inetz.googlesheetleadsync.serviceimpl.LeadFieldOptionService.class))').replace('new LeadFollowUpServiceImpl(followUps, leads, users, access)','new LeadFollowUpServiceImpl(followUps, leads, users, access, mock(com.inetz.googlesheetleadsync.serviceimpl.LeadFieldOptionService.class))')
p.write_text(s)
