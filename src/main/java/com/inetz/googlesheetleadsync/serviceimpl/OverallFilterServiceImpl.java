
package com.inetz.googlesheetleadsync.serviceimpl;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.inetz.googlesheetleadsync.service.OverallFilterService;

@Service
@Transactional(readOnly = true)
@PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
public class OverallFilterServiceImpl
        implements OverallFilterService {

    private final NamedParameterJdbcTemplate jdbc;

    private static final List<String> TABLES = List.of(
        "leads",
        "lead_follow_up",
        "counsellors",
        "gmail_sender"
    );

    private static final Map<String, String> ALIASES =
        Map.of(
            "leads", "l",
            "lead_follow_up", "f",
            "counsellors", "c",
            "gmail_sender", "g"
        );

    // Never expose credentials or secret columns.
    private static final Set<String> BLOCKED = Set.of(
        "password",
        "password_hash",
        "token_version",
        "secret",
        "webhook_secret",
        "access_token",
        "refresh_token",
        "api_key",
        "client_secret",
        "smtp_password"
    );

    public OverallFilterServiceImpl(
            NamedParameterJdbcTemplate jdbc) {

        this.jdbc = jdbc;
    }

    // =====================================
    // DATABASE COLUMN DISCOVERY
    // =====================================

    private String quote(String value) {
        return "`" + value.replace("`", "``") + "`";
    }

    private String normalize(String value) {

        return value.replace("_", "")
            .replace("-", "")
            .toLowerCase(Locale.ROOT);
    }

    private Map<String, String> columns(String table) {

        MapSqlParameterSource params =
            new MapSqlParameterSource()
                .addValue("table", table.equals("counsellors") ? "users" : table);

        List<Map<String, Object>> rows =
            jdbc.queryForList(
                """
                SELECT COLUMN_NAME, DATA_TYPE
                FROM information_schema.COLUMNS
                WHERE TABLE_SCHEMA = DATABASE()
                  AND TABLE_NAME = :table
                  AND (TABLE_NAME <> 'leads'
                       OR COLUMN_NAME NOT IN ('course', 'primary_course', 'secondary_course'))
                ORDER BY ORDINAL_POSITION
                """,
                params
            );

        Map<String, String> result =
            new LinkedHashMap<>();

        for (Map<String, Object> row : rows) {

            String column =
                String.valueOf(row.get("COLUMN_NAME"));

            if (!BLOCKED.contains(
                    column.toLowerCase(Locale.ROOT))) {

                result.put(
                    column,
                    String.valueOf(row.get("DATA_TYPE"))
                );
            }
        }

        return result;
    }

    private Map<String, Map<String, String>> schema() {

        Map<String, Map<String, String>> result =
            new LinkedHashMap<>();

        for (String table : TABLES) {
            result.put(table, columns(table));
        }

        return result;
    }

    private String existingColumn(
            Map<String, String> columns,
            String... candidates) {

        for (String candidate : candidates) {

            for (String actual : columns.keySet()) {

                if (normalize(actual)
                        .equals(normalize(candidate))) {

                    return actual;
                }
            }
        }

        return null;
    }

    // Find foreign key using MySQL metadata.
    private String relation(
            String child,
            String parent,
            Map<String, String> childColumns,
            String... candidates) {

        List<String> foreignKeys =
            jdbc.queryForList(
                """
                SELECT COLUMN_NAME
                FROM information_schema.KEY_COLUMN_USAGE
                WHERE TABLE_SCHEMA = DATABASE()
                  AND TABLE_NAME = :child
                  AND REFERENCED_TABLE_NAME = :parent
                  AND REFERENCED_COLUMN_NAME = 'id'
                ORDER BY ORDINAL_POSITION
                """,
                new MapSqlParameterSource()
                    .addValue("child", child)
                    .addValue("parent", parent.equals("counsellors") ? "users" : parent),
                String.class
            );

        if (!foreignKeys.isEmpty()) {
            return foreignKeys.get(0);
        }

        return existingColumn(childColumns, candidates);
    }

    // =====================================
    // BUILD RELATIONSHIPS
    // =====================================

    private Map<String, String> buildJoins(
            Map<String, Map<String, String>> schema) {

        Map<String, String> joins =
            new LinkedHashMap<>();

        joins.put("leads", " FROM leads l ");

        String counsellorFk = relation(
            "leads",
            "counsellors",
            schema.get("leads"),
            "counsellor_id",
            "assigned_counsellor_id",
            "assigned_to_id",
            "assigned_to"
        );

        if (counsellorFk != null) {

            joins.put(
                "counsellors",
                " LEFT JOIN users c " +
                " ON c.role = 'COUNSELLOR' AND c.id = l." + quote(counsellorFk)
            );
        }

        String followUpFk = relation(
            "lead_follow_up",
            "leads",
            schema.get("lead_follow_up"),
            "lead_id",
            "leads_id"
        );

        if (followUpFk != null) {

            joins.put(
                "lead_follow_up",
                " LEFT JOIN lead_follow_up f " +
                " ON f." + quote(followUpFk) +
                " = l.id "
            );
        }

        String gmailFollowUpFk = relation(
            "gmail_sender",
            "lead_follow_up",
            schema.get("gmail_sender"),
            "follow_up_id",
            "lead_follow_up_id"
        );

        String gmailLeadFk = relation(
            "gmail_sender",
            "leads",
            schema.get("gmail_sender"),
            "automatic_lead_id",
            "lead_id",
            "leads_id"
        );

        if (gmailFollowUpFk != null &&
                followUpFk != null) {

            joins.put(
                "gmail_sender",
                " LEFT JOIN gmail_sender g " +
                " ON g." + quote(gmailFollowUpFk) +
                " = f.id " + (gmailLeadFk == null ? "" :
                    " OR (g." + quote(gmailFollowUpFk) + " IS NULL AND g."
                        + quote(gmailLeadFk) + " = l.id) ")
            );

        } else if (gmailLeadFk != null) {

            joins.put(
                "gmail_sender",
                " LEFT JOIN gmail_sender g " +
                " ON g." + quote(gmailLeadFk) +
                " = l.id "
            );
        }

        return joins;
    }

    // =====================================
    // FIND FIELD FROM URL PARAMETER
    // =====================================

    private record Field(
        String table,
        String column,
        String dataType
    ) {}

    private Field findField(
            String inputName,
            Map<String, Map<String, String>> schema,
            Map<String, String> joins) {

        String requested = inputName.trim();

        // Convenient aliases.
        if (requested.equalsIgnoreCase("leadSource")) {

            requested = "leads.sheet_name";

            String actual = existingColumn(
                schema.get("leads"),
                "sheet_name",
                "lead_source",
                "source",
                "platform"
            );

            if (actual == null) {
                throw badRequest(
                    "Lead source column not found"
                );
            }

            requested = "leads." + actual;
        }

        if (requested.equalsIgnoreCase("counsellorName")) {
            requested = "counsellors.name";
        }

        if (requested.equalsIgnoreCase("gmailStatus")) {
            requested = "gmail_sender.status";
        }

        if (requested.equalsIgnoreCase("followUpStatus")) {
            requested = "lead_follow_up.status";
        }

        // Supports: leads.name
        //           counsellors.name
        //           gmail_sender.status
        if (requested.contains(".")) {

            String[] parts = requested.split("\\.", -1);

            if (parts.length != 2) {
                throw badRequest(
                    "Invalid field: " + inputName
                );
            }

            String table = parts[0];
            String columnName = parts[1];

            if (table.equalsIgnoreCase("lead")) {
                table = "leads";
            }

            if (table.equalsIgnoreCase("followup")) {
                table = "lead_follow_up";
            }

            if (!TABLES.contains(table)) {
                throw badRequest(
                    "Unknown table: " + table
                );
            }

            if (!joins.containsKey(table)) {
                throw badRequest(
                    "Table relationship unavailable: " +
                    table
                );
            }

            String actual = existingColumn(
                schema.get(table),
                columnName
            );

            if (actual == null) {
                throw badRequest(
                    "Unknown field: " + inputName
                );
            }

            return new Field(
                table,
                actual,
                schema.get(table).get(actual)
            );
        }

        // Status defaults to follow-up status.
        if (normalize(requested).equals("status") &&
                joins.containsKey("lead_follow_up")) {

            String status = existingColumn(
                schema.get("lead_follow_up"),
                "status",
                "follow_up_status"
            );

            if (status != null) {
                return new Field(
                    "lead_follow_up",
                    status,
                    schema.get("lead_follow_up")
                        .get(status)
                );
            }
        }

        // For duplicate column names, leads takes
        // priority. Use table.column to disambiguate.
        for (String table : TABLES) {

            if (!joins.containsKey(table)) {
                continue;
            }

            String column = existingColumn(
                schema.get(table),
                requested
            );

            if (column != null) {

                return new Field(
                    table,
                    column,
                    schema.get(table).get(column)
                );
            }
        }

        throw badRequest(
            "Unsupported filter field: " + inputName
        );
    }

    private ResponseStatusException badRequest(
            String message) {

        return new ResponseStatusException(
            HttpStatus.BAD_REQUEST,
            message
        );
    }

    private boolean isDateType(String type) {

        return List.of(
            "date",
            "datetime",
            "timestamp"
        ).contains(type.toLowerCase(Locale.ROOT));
    }

    // =====================================
    // BUILD DYNAMIC WHERE CONDITIONS
    // =====================================

    private void addFilter(
            StringBuilder where,
            MapSqlParameterSource params,
            Field field,
            String operator,
            String value,
            int index) {

        String expression =
            ALIASES.get(field.table()) +
            "." + quote(field.column());

        String parameter = "filter" + index;

        String op = operator.toLowerCase(Locale.ROOT);

        if (op.equals("contains")) {

            where.append(
                " AND LOWER(CAST(" + expression +
                " AS CHAR)) LIKE :" + parameter
            );

            params.addValue(
                parameter,
                "%" + escapeLike(value.toLowerCase(
                    Locale.ROOT)) + "%"
            );

            return;
        }

        // Calendar-day equality for date/datetime.
        // Example: ?follow_up_date=2026-12-01
        if (op.equals("eq") &&
                isDateType(field.dataType()) &&
                value.matches("\\d{4}-\\d{2}-\\d{2}")) {

            where.append(
                " AND DATE(" + expression +
                ") = :" + parameter
            );

            params.addValue(parameter, value);
            return;
        }

        String sqlOperator = switch (op) {
            case "eq" -> "=";
            case "ne" -> "<>";
            case "gte" -> ">=";
            case "lte" -> "<=";
            case "gt" -> ">";
            case "lt" -> "<";
            default -> throw badRequest(
                "Unsupported operator: " + operator
            );
        };

        // Date-range values with YYYY-MM-DD apply
        // to the entire calendar day.
        if (isDateType(field.dataType()) &&
                value.matches("\\d{4}-\\d{2}-\\d{2}")) {

            expression = "DATE(" + expression + ")";
        }

        where.append(
            " AND LOWER(CAST(" + expression +
            " AS CHAR)) "
        );

        // For ranges, compare values in their
        // actual SQL date/numeric type, not as text.
        if (!op.equals("eq") && !op.equals("ne")) {

            String typedExpression =
                ALIASES.get(field.table()) +
                "." + quote(field.column());

            if (isDateType(field.dataType()) &&
                    value.matches("\\d{4}-\\d{2}-\\d{2}")) {

                typedExpression =
                    "DATE(" + typedExpression + ")";
            }

            int lastAnd = where.lastIndexOf(" AND ");

            where.delete(lastAnd, where.length());

            where.append(
                " AND " + typedExpression +
                " " + sqlOperator +
                " :" + parameter
            );

        } else {

            where.append(
                sqlOperator +
                " LOWER(:" + parameter + ")"
            );
        }

        params.addValue(parameter, value);
    }

    private String escapeLike(String value) {

        return value.replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_");
    }

    // =====================================
    // AVAILABLE FILTER FIELDS
    // =====================================

    @Override
    public Map<String, Object> getAvailableFields() {

        Map<String, Object> result =
            new LinkedHashMap<>();

        Map<String, Map<String, String>> schema =
            schema();

        for (String table : TABLES) {
            result.put(
                table,
                new ArrayList<>(
                    schema.get(table).keySet()
                )
            );
        }

        return result;
    }

    // =====================================
    // MAIN DYNAMIC FILTER API
    // =====================================

    @Override
    public Map<String, Object> filterRecords(
            Map<String, String> filters) {

        Map<String, String> input =
            filters == null
                ? Map.of()
                : new LinkedHashMap<>(filters);

        int page = parseInt(
            input.getOrDefault("page", "0"),
            "page"
        );

        int size = parseInt(
            input.getOrDefault("size", "20"),
            "size"
        );

        if (page < 0 ||
                size < 1 ||
                size > 100 ||
                (long) page * size > Integer.MAX_VALUE) {

            throw badRequest(
                "page must be >= 0; size must be 1 to 100"
            );
        }

        Map<String, Map<String, String>> schema =
            schema();

        Map<String, String> joins =
            buildJoins(schema);

        StringBuilder from =
            new StringBuilder(joins.get("leads"));

        // Follow-up must precede Gmail when Gmail
        // links through follow-up.
        for (String table : List.of(
                "counsellors",
                "lead_follow_up",
                "gmail_sender")) {

            if (joins.containsKey(table)) {
                from.append(joins.get(table));
            }
        }

        StringBuilder where =
            new StringBuilder(" WHERE 1=1 ");

        MapSqlParameterSource params =
            new MapSqlParameterSource();

        int index = 0;

        for (Map.Entry<String, String> entry :
                input.entrySet()) {

            String key = entry.getKey();
            String value = entry.getValue();

            if (key.equals("page") ||
                    key.equals("size")) {
                continue;
            }

            if (value == null || value.isBlank()) {
                continue;
            }

            String operator = "eq";
            String fieldName = key;

            // Supported:
            // name__contains=arun
            // created_at__gte=2026-12-01
            // created_at__lte=2026-12-31
            if (key.contains("__")) {

                String[] pieces = key.split("__", 2);

                fieldName = pieces[0];
                operator = pieces[1];
            }

            Field field = findField(
                fieldName,
                schema,
                joins
            );

            // Searching name directly uses
            // partial matching by default.
            if (operator.equals("eq") &&
                    normalize(fieldName).equals("name")) {

                operator = "contains";
            }

            addFilter(
                where,
                params,
                field,
                operator,
                value.trim(),
                index++
            );
        }

        String baseSql =
            from.toString() + where.toString();

        // Total matching joined records.
        Long totalRows = jdbc.queryForObject(
            "SELECT COUNT(*) " + baseSql,
            params,
            Long.class
        );

        // Total distinct matching leads.
        Long totalLeads = jdbc.queryForObject(
            "SELECT COUNT(DISTINCT l.id) " + baseSql,
            params,
            Long.class
        );

        // Each column uses table.column alias,
        // avoiding duplicate names like id/status.
        List<String> selectColumns =
            new ArrayList<>();

        for (String table : TABLES) {

            if (!joins.containsKey(table)) {
                continue;
            }

            String alias = ALIASES.get(table);

            for (String column :
                    schema.get(table).keySet()) {

                selectColumns.add(
                    alias + "." + quote(column) +
                    " AS " +
                    quote(table + "." + column)
                );
            }
        }

        String selectSql =
            "SELECT " +
            String.join(", ", selectColumns) +
            baseSql +
            " ORDER BY l.id DESC " +
            " LIMIT :limitValue OFFSET :offsetValue";

        params.addValue("limitValue", size);
        params.addValue(
            "offsetValue",
            (long) page * size
        );

        List<Map<String, Object>> records =
            jdbc.queryForList(
                selectSql,
                params
            );

        Map<String, Object> result =
            new LinkedHashMap<>();

        result.put("filters", input);
        result.put(
            "totalRecords",
            totalRows == null ? 0L : totalRows
        );
        result.put(
            "totalDistinctLeads",
            totalLeads == null ? 0L : totalLeads
        );
        result.put("page", page);
        result.put("size", size);
        result.put("records", records);

        return result;
    }

    private int parseInt(String value, String field) {

        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ex) {
            throw badRequest(
                "Invalid " + field + ": " + value
            );
        }
    }
}
