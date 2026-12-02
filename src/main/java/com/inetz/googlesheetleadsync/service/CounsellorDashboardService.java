
package com.inetz.googlesheetleadsync.service;

import java.util.List;
import java.util.Map;

public interface CounsellorDashboardService {

    // All counsellors
    List<Map<String, Object>> getOverallPerformance();

    // Selected counsellor
    Map<String, Object> getCounsellorOverview(Long id);

    // Logged-in counsellor
    Map<String, Object> getMyPerformance();
}
