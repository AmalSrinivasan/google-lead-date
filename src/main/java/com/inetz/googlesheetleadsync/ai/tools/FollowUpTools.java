
package com.inetz.googlesheetleadsync.ai.tools;

import org.springframework.stereotype.Component;

import com.inetz.googlesheetleadsync.ai.LmsQueryExecutor;
import com.inetz.googlesheetleadsync.ai.LmsQueryPlan;

@Component
public class FollowUpTools implements LmsTool {

    private final LmsQueryExecutor executor;

    public FollowUpTools(LmsQueryExecutor executor) {
        this.executor = executor;
    }

    @Override
    public String name() {
        return "query_followups";
    }

    @Override
    public String table() {
        return "lead_follow_up";
    }

    @Override
    public String description() {
        return """
            Retrieve and analyze follow-up records.

            Use for:
            - Scheduled follow-ups
            - Completed calls
            - Pending recorded activities
            - Follow-up type and status
            - Follow-up outcomes
            - Activities by counsellor
            - Activities by lead
            - Follow-ups on specified dates
            - Follow-up counts and statistics

            Use query_leads for questions asking
            which leads have no completed calls.

            A scheduled call is not proof
            that the call was completed.
            """;
    }

    @Override
    public String execute(LmsQueryPlan plan) {
        return executor.execute(plan);
    }
}
