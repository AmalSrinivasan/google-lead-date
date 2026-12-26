
package com.inetz.googlesheetleadsync.ai;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Component;

import com.inetz.googlesheetleadsync.ai.tools.LmsTool;

import tools.jackson.databind.ObjectMapper;

@Component
public class LmsToolRegistry {

    private final Map<String, LmsTool> tools;
    private final ObjectMapper mapper;

    public LmsToolRegistry(
            List<LmsTool> availableTools,
            ObjectMapper mapper) {

        this.mapper = mapper;

        this.tools = availableTools.stream()
            .collect(Collectors.toUnmodifiableMap(
                LmsTool::name,
                Function.identity()
            ));
    }

    public List<Map<String, Object>> definitions() {

        List<Map<String, Object>> result =
            new ArrayList<>();

        for (LmsTool tool : tools.values()) {

            Map<String, Object> function =
                new LinkedHashMap<>();

            function.put("name", tool.name());

            function.put(
                "description",
                tool.description()
            );

            function.put(
                "parameters",
                parameterSchema()
            );

            result.add(Map.of(
                "type", "function",
                "function", function
            ));
        }

        return result;
    }

    private Map<String, Object> parameterSchema() {

        Map<String, Object> filterProperties =
            new LinkedHashMap<>();

        filterProperties.put(
            "field",
            Map.of("type", "string")
        );

        filterProperties.put(
            "operator",
            Map.of(
                "type", "string",
                "enum", List.of(
                    "EQUALS",
                    "NOT_EQUALS",
                    "CONTAINS",
                    "ON",
                    "BEFORE",
                    "AFTER",
                    "IS_NULL",
                    "IS_NOT_NULL"
                )
            )
        );

        filterProperties.put(
            "value",
            Map.of(
                "type", List.of("string", "null")
            )
        );

        Map<String, Object> filterSchema =
            Map.of(
                "type", "object",
                "properties", filterProperties,
                "required", List.of(
                    "field", "operator", "value"
                )
            );

        Map<String, Object> relatedProperties =
            new LinkedHashMap<>();

        relatedProperties.put(
            "table",
            Map.of("type", "string")
        );

        relatedProperties.put(
            "operator",
            Map.of(
                "type", "string",
                "enum", List.of(
                    "EXISTS", "NOT_EXISTS"
                )
            )
        );

        relatedProperties.put(
            "filters",
            Map.of(
                "type", "array",
                "items", filterSchema
            )
        );

        Map<String, Object> relatedSchema =
            Map.of(
                "type", "object",
                "properties", relatedProperties,
                "required", List.of(
                    "table", "operator", "filters"
                )
            );

        Map<String, Object> metricProperties =
            new LinkedHashMap<>();

        metricProperties.put(
            "name",
            Map.of("type", "string")
        );

        metricProperties.put(
            "operation",
            Map.of(
                "type", "string",
                "enum", List.of(
                    "COUNT_IF", "RATE"
                )
            )
        );

        metricProperties.put(
            "filters",
            Map.of(
                "type", "array",
                "items", filterSchema
            )
        );

        Map<String, Object> metricSchema =
            Map.of(
                "type", "object",
                "properties", metricProperties,
                "required", List.of(
                    "name", "operation", "filters"
                )
            );

        Map<String, Object> properties =
            new LinkedHashMap<>();

        properties.put(
            "table",
            Map.of(
                "type", List.of("string", "null"),
                "description",
                "Database table. Required for analytics."
            )
        );

        properties.put(
            "operation",
            Map.of(
                "type", "string",
                "enum", List.of(
                    "LIST", "COUNT", "GROUP"
                )
            )
        );

        properties.put(
            "selectFields",
            Map.of(
                "type", "array",
                "items", Map.of(
                    "type", "string"
                )
            )
        );

        properties.put(
            "filters",
            Map.of(
                "type", "array",
                "items", filterSchema
            )
        );

        properties.put(
            "relatedConditions",
            Map.of(
                "type", "array",
                "items", relatedSchema
            )
        );

        properties.put(
            "groupBy",
            Map.of(
                "type", List.of("string", "null")
            )
        );

        properties.put(
            "metrics",
            Map.of(
                "type", "array",
                "items", metricSchema
            )
        );

        properties.put(
            "sortBy",
            Map.of(
                "type", List.of("string", "null")
            )
        );

        properties.put(
            "sortDirection",
            Map.of(
                "type", List.of("string", "null"),
                "enum", Arrays.asList(
                    "ASC", "DESC", null
                )
            )
        );

        properties.put(
            "limit",
            Map.of(
                "type", "integer",
                "minimum", 1,
                "maximum", 50
            )
        );

        return Map.of(
            "type", "object",
            "properties", properties,
            "required", List.of("operation")
        );
    }

    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public String execute(
            String toolName,
            String argumentsJson) {

        LmsTool tool = tools.get(toolName);

        if (tool == null) {
            return "ERROR: Unknown LMS tool.";
        }

        LmsQueryPlan requested;

        try {

            requested = mapper.readValue(
                argumentsJson,
                LmsQueryPlan.class
            );

        } catch (Exception ex) {

            return "ERROR: Invalid tool arguments.";
        }

        if (requested == null ||
                requested.operation() == null) {
            return "ERROR: Missing query operation.";
        }

        String table = tool.table();

        if (table == null) {
            table = requested.table();
        }

        if (table == null ||
                !Set.of(
                    "leads",
                    "counsellors",
                    "lead_follow_up",
                    "gmail_sender"
                ).contains(table)) {

            return "ERROR: Unsupported LMS table.";
        }

        String operation = requested.operation()
            .trim()
            .toUpperCase(Locale.ROOT);

        if (!Set.of("LIST", "COUNT", "GROUP")
                .contains(operation)) {

            return "ERROR: Unsupported operation.";
        }

        String direction =
            requested.sortDirection() == null
                ? null
                : requested.sortDirection()
                    .trim()
                    .toUpperCase(Locale.ROOT);

        int limit = requested.limit() == null
            ? 20
            : Math.max(
                1,
                Math.min(50, requested.limit())
            );

        LmsQueryPlan plan = new LmsQueryPlan(
            table,
            operation,
            requested.selectFields(),
            requested.filters(),
            requested.relatedConditions(),
            requested.groupBy(),
            requested.metrics(),
            requested.sortBy(),
            direction,
            limit
        );

        /*
         * SECURITY:
         *
         * The current implementation is intended
         * for trusted development use.
         *
         * Before production:
         * 1. Require authenticated users.
         * 2. Authorize tool and field access.
         * 3. Enforce tenant/owner visibility
         *    inside the database query itself.
         * 4. Block unauthorized PII retrieval.
         */

        try {

            return tool.execute(plan);

        } catch (Exception ex) {

            return "ERROR: LMS database query failed.";
        }
    }
}
