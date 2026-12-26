package com.inetz.googlesheetleadsync.service;

import java.util.Map;

public interface DashboardService {

    Map<String, Object> getOverview();

    Map<String, Object> getSummary(String period, String value);

    Map<String, LeadCounts> getLeadBreakdown();

    record LeadCounts(Map<String, Long> byProgramType, Map<String, Long> bySource) {}
}
