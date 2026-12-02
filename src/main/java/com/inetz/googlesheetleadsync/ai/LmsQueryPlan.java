
package com.inetz.googlesheetleadsync.ai;

import java.util.List;

public record LmsQueryPlan(
    String table,
    String operation,
    List<String> selectFields,
    List<Filter> filters,
    List<RelatedCondition> relatedConditions,
    String groupBy,
    List<Metric> metrics,
    String sortBy,
    String sortDirection,
    Integer limit
) {
    public record Filter(
        String field,
        String operator,
        String value
    ) {}

    public record RelatedCondition(
        String table,
        String operator,
        List<Filter> filters
    ) {}

    public record Metric(
        String name,
        String operation,
        List<Filter> filters
    ) {}
}
