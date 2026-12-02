
package com.inetz.googlesheetleadsync.ai.tools;

import com.inetz.googlesheetleadsync.ai.LmsQueryPlan;

public interface LmsTool {

    String name();

    String description();

    String table();

    String execute(LmsQueryPlan plan);
}
