from pathlib import Path
b=Path('src/main/java/com/inetz/googlesheetleadsync')
def edit(p,a,z):
 f=b/p;s=f.read_text();assert a in s,p;f.write_text(s.replace(a,z),encoding='utf8')
p='serviceimpl/LeadServiceImpl.java'
edit(p,'    private final AccessService accessService;','    private final AccessService accessService;\n    private final LeadFieldOptionService fieldOptions;')
edit(p,'            AccessService accessService) {','            AccessService accessService, LeadFieldOptionService fieldOptions) {')
edit(p,'        this.accessService = accessService;','        this.accessService = accessService;\n        this.fieldOptions = fieldOptions;')
edit(p,'    private Lead saveNewLead(LeadModel model) {\n        Lead lead = toEntity(model);','    private Lead saveNewLead(LeadModel model) {\n        validateChoices(model, null);\n        Lead lead = toEntity(model);')
edit(p,'            Lead lead = toEntity(model);\n            lead.setAssignedCounsellor(target);','            try { validateChoices(model, null); } catch (ResponseStatusException ex) { errors.add(new ExcelRowError(row.rowNumber(), ex.getReason())); continue; }\n            Lead lead = toEntity(model);\n            lead.setAssignedCounsellor(target);')
edit(p,'        if (model.getName() != null)\n            lead.setName(model.getName());','        validateChoices(model, lead);\n        if (model.getName() != null)\n            lead.setName(model.getName());')
needle='    private Lead saveLeadWithFirstFollowUp(Lead lead, String remarks) {'
block='''    private void validateChoices(LeadModel m, Lead previous) {
        fieldOptions.validate("programType", m.getProgramType(), previous == null ? null : previous.getProgramType());
        fieldOptions.validate("domain", m.getDomain(), previous == null ? null : previous.getDomain());
        fieldOptions.validate("duration", m.getDuration(), previous == null ? null : previous.getDuration());
        fieldOptions.validate("leadSource", m.getLeadSource() == null && previous == null ? m.getSheetName() : m.getLeadSource(), previous == null ? null : previous.getLeadSource());
        fieldOptions.validate("leadStage", m.getLeadStage() == null && previous == null ? "NEW" : m.getLeadStage(), previous == null ? null : previous.getLeadStage());
        fieldOptions.validate("learningMode", m.getLearningMode(), previous == null ? null : previous.getLearningMode());
    }

'''
edit(p,needle,block+needle)
# Webhook passes through saveNewLead; validation is shared.
p='serviceimpl/LeadFollowUpServiceImpl.java'
edit(p,'    private final AccessService accessService;','    private final AccessService accessService;\n    private final LeadFieldOptionService fieldOptions;')
edit(p,'            AccessService accessService) {','            AccessService accessService, LeadFieldOptionService fieldOptions) {')
edit(p,'        this.accessService = accessService;','        this.accessService = accessService;\n        this.fieldOptions = fieldOptions;')
edit(p,'        f.setStatus("PENDING");','        fieldOptions.validate("status", "PENDING", null);\n        fieldOptions.validate("leadStageAtTime", lead.getLeadStage(), null);\n        f.setStatus("PENDING");')
edit(p,'            f.setStatus(requested);','            fieldOptions.validate("status", requested, f.getStatus());\n            f.setStatus(requested);')
edit(p,'            f.setLeadStageAtTime(m.getLeadStageAtTime());','            fieldOptions.validate("leadStageAtTime", m.getLeadStageAtTime(), f.getLeadStageAtTime());\n            f.setLeadStageAtTime(m.getLeadStageAtTime());')
p='config/SecurityConfig.java'
edit(p,'                .requestMatchers("/api/email-templates", "/api/email-templates/**")','                .requestMatchers("/api/lead-field-options", "/api/lead-field-options/**")\n                    .hasAnyRole("SUPER_ADMIN", "ADMIN", "COUNSELLOR")\n                .requestMatchers("/api/email-templates", "/api/email-templates/**")')
