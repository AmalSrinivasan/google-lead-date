
package com.inetz.googlesheetleadsync.ai.tools;

import org.springframework.stereotype.Component;

import com.inetz.googlesheetleadsync.ai.LmsQueryExecutor;
import com.inetz.googlesheetleadsync.ai.LmsQueryPlan;

@Component
public class AnalyticsTools implements LmsTool {

    private final LmsQueryExecutor executor;

    public AnalyticsTools(LmsQueryExecutor executor) {
        this.executor = executor;
    }

    @Override
    public String name() {
        return "business_analytics";
    }

    @Override
    public String table() {
        // Analytics accepts any approved LMS table.
        return null;
    }

    @Override
    public String description() {
        return """
            Analyze recorded LMS business performance.

            Use for:
            - Total lead counts
            - Analysis by domain or program type
            - Source-wise analysis
            - User-wise lead performance
            - Enrolled lead counts
            - Supported conversion percentages
            - Follow-up statistics
            - Email sending statistics
            - Time-period comparisons supported
              by the query engine

            Choose a valid LMS table.

            Supports LIST, COUNT and GROUP,
            including GROUP metrics COUNT_IF
            and RATE.

            Use multiple tool calls if a question
            requires several separate analyses.
            Do not invent unsupported calculations.
            """;
    }

    @Override
    public String execute(LmsQueryPlan plan) {
        return executor.execute(plan);
    }
}
