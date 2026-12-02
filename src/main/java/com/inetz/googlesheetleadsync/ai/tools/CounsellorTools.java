
package com.inetz.googlesheetleadsync.ai.tools;

import org.springframework.stereotype.Component;

import com.inetz.googlesheetleadsync.ai.LmsQueryExecutor;
import com.inetz.googlesheetleadsync.ai.LmsQueryPlan;

@Component
public class CounsellorTools implements LmsTool {

    private final LmsQueryExecutor executor;

    public CounsellorTools(LmsQueryExecutor executor) {
        this.executor = executor;
    }

    @Override
    public String name() {
        return "query_counsellors";
    }

    @Override
    public String table() {
        return "counsellors";
    }

    @Override
    public String description() {
        return """
            Search and analyze counsellors.

            Use for:
            - Counsellor names and IDs
            - Active counsellors
            - Auto-assignment status
            - Counsellor record creation date
            - Counsellors with assigned leads
            - Counsellors with recorded follow-ups
            - Counsellors without matching activities

            For leads grouped by assigned counsellor,
            use query_leads or business_analytics.

            The counsellor record creation date
            is not necessarily their employment
            joining date.
            """;
    }

    @Override
    public String execute(LmsQueryPlan plan) {
        return executor.execute(plan);
    }
}
