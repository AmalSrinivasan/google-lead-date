
package com.inetz.googlesheetleadsync.ai.tools;

import org.springframework.stereotype.Component;

import com.inetz.googlesheetleadsync.ai.LmsQueryExecutor;
import com.inetz.googlesheetleadsync.ai.LmsQueryPlan;

@Component
public class LeadTools implements LmsTool {

    private final LmsQueryExecutor executor;

    public LeadTools(LmsQueryExecutor executor) {
        this.executor = executor;
    }

    @Override
    public String name() {
        return "query_leads";
    }

    @Override
    public String table() {
        return "leads";
    }

    @Override
    public String description() {
        return """
            Search and analyze LMS leads.

            Use for:
            - Individual lead details
            - Leads by name, domain, program type or source
            - Lead stage and enrollment
            - Assigned counsellors
            - Leads created today or during a period
            - Counts by domain, program type, source or stage
            - Leads with or without recorded follow-ups
            - Lead conversion rates

            Supports LIST, COUNT and GROUP.
            Supports combinations of approved filters.

            Never invent lead information.
            """;
    }

    @Override
    public String execute(LmsQueryPlan plan) {
        return executor.execute(plan);
    }
}
