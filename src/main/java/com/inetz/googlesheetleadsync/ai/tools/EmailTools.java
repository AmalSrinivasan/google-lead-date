
package com.inetz.googlesheetleadsync.ai.tools;

import org.springframework.stereotype.Component;

import com.inetz.googlesheetleadsync.ai.LmsQueryExecutor;
import com.inetz.googlesheetleadsync.ai.LmsQueryPlan;

@Component
public class EmailTools implements LmsTool {

    private final LmsQueryExecutor executor;

    public EmailTools(LmsQueryExecutor executor) {
        this.executor = executor;
    }

    @Override
    public String name() {
        return "query_emails";
    }

    @Override
    public String table() {
        return "gmail_sender";
    }

    @Override
    public String description() {
        return """
            Search recorded outgoing LMS emails.

            Use for:
            - Email history
            - Email subjects
            - Sending status
            - Sent dates
            - Emails associated with leads
            - Successful or failed sending records
            - Daily or monthly email counts

            Do not claim an email was read
            or replied to unless such information
            is independently recorded in the LMS.
            """;
    }

    @Override
    public String execute(LmsQueryPlan plan) {
        return executor.execute(plan);
    }
}
