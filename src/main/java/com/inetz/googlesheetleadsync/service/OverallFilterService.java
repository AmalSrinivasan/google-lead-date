
package com.inetz.googlesheetleadsync.service;

import java.util.Map;

public interface OverallFilterService {

    Map<String, Object> filterRecords(
        Map<String, String> filters
    );

    Map<String, Object> getAvailableFields();
}
