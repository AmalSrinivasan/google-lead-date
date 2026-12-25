from pathlib import Path
p=Path('src/main/java/com/inetz/googlesheetleadsync/serviceimpl/LeadFollowUpServiceImpl.java');s=p.read_text();s=s.replace('        fieldOptions.validate("leadStageAtTime", lead.getLeadStage(), null);\n','');s=s.replace('''            if (!requested.equals("PENDING")
                    && !requested.equals("COMPLETED")
                    && !requested.equals("CANCELLED")) {

                throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid status"
                );
            }
''','');s=s.replace('''            if (!"PENDING".equalsIgnoreCase(f.getStatus())
                    && !f.getStatus().equalsIgnoreCase(requested)) {''','''            if (!"PENDING".equalsIgnoreCase(f.getStatus())
                    && !f.getStatus().equalsIgnoreCase(requested)) {''');p.write_text(s)
p=Path('src/main/java/com/inetz/googlesheetleadsync/serviceimpl/LeadFieldOptionService.java');s=p.read_text();s=s.replace('''            jdbc.queryForList("select distinct lead_stage_at_time''','''            jdbc.queryForList("select distinct lead_stage from leads where lead_stage is not null and trim(lead_stage) <> ''", String.class)
                .forEach(value -> seed("leadStageAtTime", value));
            jdbc.queryForList("select distinct lead_stage_at_time''');p.write_text(s)
