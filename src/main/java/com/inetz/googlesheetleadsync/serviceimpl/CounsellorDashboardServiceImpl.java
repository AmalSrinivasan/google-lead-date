
package com.inetz.googlesheetleadsync.serviceimpl;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.Year;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import com.inetz.googlesheetleadsync.entity.User;
import com.inetz.googlesheetleadsync.security.AccessService;
import com.inetz.googlesheetleadsync.service.CounsellorDashboardService;

@Service
@Transactional(readOnly = true)
public class CounsellorDashboardServiceImpl
        implements CounsellorDashboardService {

    private final JdbcTemplate jdbc;
    private final AccessService access;

    @Value("${app.dashboard.conversion-status:ENROLLED}")
    private String conversionStatus;

    @Value("${app.dashboard.email-success-status:SENT}")
    private String emailSuccessStatus;

    @Value("${app.dashboard.timezone:Asia/Kolkata}")
    private String timezone;

    public CounsellorDashboardServiceImpl(
            JdbcTemplate jdbc,
            AccessService access) {

        this.jdbc = jdbc;
        this.access = access;
    }

    @Override
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public Map<String, Object> getCounsellorSummary(Long id, String period, String value) {
        return summary(id, period, value);
    }

    @Override
    @PreAuthorize("hasRole('COUNSELLOR')")
    public Map<String, Object> getMySummary(String period, String value) {
        User user = access.currentUser();
        if (user == null || user.getRole() != com.inetz.googlesheetleadsync.entity.Role.COUNSELLOR)
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Counsellor account required");
        return summary(user.getId(), period, value);
    }

    private Map<String, Object> summary(Long id, String period, String value) {
        Map<String, Object> existing = calculate(id);
        String selected = period.toLowerCase(Locale.ROOT);
        LocalDate today = LocalDate.now(ZoneId.of(timezone));
        LocalDate start;
        LocalDate end;
        try {
            switch (selected) {
                case "all" -> { start = null; end = null; }
                case "today" -> { start = today; end = start.plusDays(1); }
                case "this_month" -> { start = today.withDayOfMonth(1); end = start.plusMonths(1); }
                case "this_year" -> { start = today.withDayOfYear(1); end = start.plusYears(1); }
                case "date" -> { start = LocalDate.parse(value); end = start.plusDays(1); }
                case "month" -> { start = YearMonth.parse(value).atDay(1); end = start.plusMonths(1); }
                case "year" -> { start = Year.parse(value).atDay(1); end = start.plusYears(1); }
                default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid period");
            }
        } catch (DateTimeParseException | NullPointerException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Provide value as YYYY-MM-DD, YYYY-MM, or YYYY");
        }
        String assignment = findRelationColumn("leads", "users", "assigned_counsellor_id", "assigned_to_id");
        if (assignment == null) throw new IllegalStateException("Lead assignment column unavailable");
        String fk = qi(assignment);
        String dateFilter = start == null ? "" : " AND l.created_at >= ? AND l.created_at < ?";
        List<Object> params = new ArrayList<>();
        params.add(id);
        if (start != null) { params.add(start.atStartOfDay()); params.add(end.atStartOfDay()); }
        long leadCount = count("SELECT COUNT(*) FROM leads l WHERE l." + fk + " = ?" + dateFilter, params.toArray());
        Map<String, Long> programs = new LinkedHashMap<>();
        Map<String, Long> sources = new LinkedHashMap<>();
        jdbc.query("SELECT l.program_type, l.lead_source FROM leads l WHERE l." + fk + " = ?" + dateFilter, row -> {
            String program = row.getString("program_type");
            String source = row.getString("lead_source");
            if (program != null && !program.isBlank()) programs.merge(program.strip().toLowerCase(Locale.ROOT), 1L, Long::sum);
            if (source != null && !source.isBlank()) sources.merge(source.strip().toLowerCase(Locale.ROOT), 1L, Long::sum);
        }, params.toArray());
        String dateSuffix = start == null ? "" : " AND %s >= ? AND %s < ?";
        List<Object> taskParams = new ArrayList<>();
        taskParams.add(id);
        if (start != null) { taskParams.add(start.atStartOfDay()); taskParams.add(end.atStartOfDay()); }
        long followUps = count("SELECT COUNT(*) FROM lead_follow_up f WHERE f.assigned_to = ?" + dateSuffix.formatted("f.created_at", "f.created_at"), taskParams.toArray());
        List<Object> emailParams = new ArrayList<>();
        emailParams.add(id); emailParams.add(emailSuccessStatus);
        if (start != null) { emailParams.add(start.atStartOfDay()); emailParams.add(end.atStartOfDay()); }
        long emails = count("SELECT COUNT(*) FROM gmail_sender g LEFT JOIN lead_follow_up f ON f.id = g.follow_up_id WHERE COALESCE(g.automatic_counsellor_id, f.assigned_to) = ? AND g.status = ?" + dateSuffix.formatted("g.sent_at", "g.sent_at"), emailParams.toArray());
        Long conversions = null;
        if (start == null) conversions = count("SELECT COUNT(*) FROM leads l WHERE l." + fk + " = ? AND UPPER(TRIM(l.lead_stage)) = UPPER(?)", id, conversionStatus);
        else if (hasColumn("leads", "converted_at")) conversions = count("SELECT COUNT(*) FROM leads l WHERE l." + fk + " = ? AND UPPER(TRIM(l.lead_stage)) = UPPER(?) AND l.converted_at >= ? AND l.converted_at < ?", id, conversionStatus, start.atStartOfDay(), end.atStartOfDay());
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("counsellorId", id); result.put("counsellorName", existing.get("counsellorName"));
        result.put("period", selected); result.put("startDate", start); result.put("endDateExclusive", end); result.put("timezone", timezone);
        result.put("totalLeads", leadCount); result.put("totalFollowUps", followUps); result.put("emailsSent", emails);
        result.put("conversionCount", conversions); result.put("byProgramType", programs); result.put("bySource", sources);
        return result;
    }

    // =====================================
    // DATABASE HELPER METHODS
    // =====================================

    private long count(String sql, Object... params) {

        Long result = jdbc.queryForObject(
            sql, Long.class, params
        );

        return result == null ? 0L : result;
    }

    private boolean hasColumn(
            String table,
            String column) {

        return count(
            """
            SELECT COUNT(*)
            FROM information_schema.columns
            WHERE table_schema = DATABASE()
              AND table_name = ?
              AND column_name = ?
            """,
            table,
            column
        ) > 0;
    }

    // Quote database-derived identifiers safely.
    private String qi(String identifier) {
        return "`" + identifier.replace("`", "``") + "`";
    }

    // Identify a relationship column from the database.
    // First check foreign keys, then known naming conventions.
    private String findRelationColumn(
            String table,
            String referencedTable,
            String... alternatives) {

        List<String> foreignKeys = jdbc.queryForList(
            """
            SELECT COLUMN_NAME
            FROM information_schema.KEY_COLUMN_USAGE
            WHERE TABLE_SCHEMA = DATABASE()
              AND TABLE_NAME = ?
              AND REFERENCED_TABLE_NAME = ?
              AND REFERENCED_COLUMN_NAME = 'id'
            ORDER BY ORDINAL_POSITION
            """,
            String.class,
            table,
            referencedTable
        );

        if (!foreignKeys.isEmpty()) {
            return foreignKeys.get(0);
        }

        for (String candidate : alternatives) {
            if (hasColumn(table, candidate)) {
                return candidate;
            }
        }

        return null;
    }

    private double percentage(
            long converted,
            long total) {

        if (total == 0) {
            return 0.0;
        }

        return Math.round(
            converted * 10000.0 / total
        ) / 100.0;
    }

    // Count records inside a date range.
    // Returns null if the timestamp is unavailable.
    private Long dateCount(
            String baseSql,
            String dateExpression,
            boolean dateAvailable,
            LocalDateTime from,
            LocalDateTime to,
            Object... baseParams) {

        if (!dateAvailable) {
            return null;
        }

        Object[] params =
            Arrays.copyOf(baseParams, baseParams.length + 2);

        params[baseParams.length] = from;
        params[baseParams.length + 1] = to;

        return count(
            baseSql +
            " AND " + dateExpression + " >= ?" +
            " AND " + dateExpression + " < ?",
            params
        );
    }

    // =====================================
    // 1. OVERALL COUNSELLOR PERFORMANCE
    // =====================================

    @Override
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public List<Map<String, Object>> getOverallPerformance() {

        List<Long> ids = jdbc.queryForList(
            """
            SELECT id
            FROM users
            WHERE role = 'COUNSELLOR'
            ORDER BY id
            """,
            Long.class
        );

        return ids.stream()
            .map(this::calculate)
            .toList();
    }

    // =====================================
    // 2. SINGLE COUNSELLOR PERFORMANCE
    // =====================================

    @Override
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public Map<String, Object> getCounsellorOverview(
            Long counsellorId) {

        return calculate(counsellorId);
    }

    // =====================================
    // 3. LOGGED-IN COUNSELLOR DASHBOARD
    // =====================================

    @Override
    @PreAuthorize("hasRole('COUNSELLOR')")
    public Map<String, Object> getMyPerformance() {

        User user = access.currentUser();

        if (user.getRole() != com.inetz.googlesheetleadsync.entity.Role.COUNSELLOR) {
            throw new ResponseStatusException(
                HttpStatus.FORBIDDEN,
                "User account is not linked"
            );
        }

        return calculate(
            user.getId()
        );
    }

    // =====================================
    // 4. COMMON DASHBOARD CALCULATION
    // =====================================

    private Map<String, Object> calculate(
            Long counsellorId) {

        if (counsellorId == null) {
            throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "User ID is required"
            );
        }

        String counsellorName = jdbc.query(
            """
            SELECT name
            FROM users
            WHERE role = 'COUNSELLOR' AND id = ?
            """,
            rs -> rs.next()
                ? rs.getString("name")
                : null,
            counsellorId
        );

        if (counsellorName == null) {
            throw new ResponseStatusException(
                HttpStatus.NOT_FOUND,
                "User not found"
            );
        }

        // Discover lead-to-counsellor relationship.
        String leadCounsellorColumn = findRelationColumn(
            "leads",
            "users",
            "counsellor_id",
            "assigned_counsellor_id",
            "assigned_counsellor",
            "assigned_to_id"
        );

        if (leadCounsellorColumn == null) {
            throw new IllegalStateException(
                "Cannot identify counsellor assignment " +
                "column in leads. Check SHOW COLUMNS FROM leads."
            );
        }

        String leadFk = qi(leadCounsellorColumn);

        // Discover follow-up-to-lead relationship.
        String followUpLeadColumn = findRelationColumn(
            "lead_follow_up",
            "leads",
            "lead_id",
            "leads_id"
        );

        // Discover email-to-follow-up relationship.
        String emailFollowUpColumn = findRelationColumn(
            "gmail_sender",
            "lead_follow_up",
            "follow_up_id",
            "lead_follow_up_id"
        );

        LocalDate today = LocalDate.now(
            ZoneId.of(timezone)
        );

        LocalDateTime todayStart =
            today.atStartOfDay();

        LocalDateTime tomorrowStart =
            today.plusDays(1).atStartOfDay();

        LocalDateTime monthStart =
            today.withDayOfMonth(1).atStartOfDay();

        LocalDateTime nextMonthStart =
            today.withDayOfMonth(1)
                .plusMonths(1)
                .atStartOfDay();

        Map<String, Object> dashboard =
            new LinkedHashMap<>();

        dashboard.put("counsellorId", counsellorId);
        dashboard.put("counsellorName", counsellorName);

        // =====================================
        // A. LEADS
        // =====================================

        String leadQuery =
            "SELECT COUNT(*) FROM leads l " +
            "WHERE l." + leadFk + " = ?";

        long totalLeads = count(
            leadQuery,
            counsellorId
        );

        boolean leadDateAvailable =
            hasColumn("leads", "created_at");

        Long todayLeads = dateCount(
            leadQuery,
            "l.created_at",
            leadDateAvailable,
            todayStart,
            tomorrowStart,
            counsellorId
        );

        Long monthlyLeads = dateCount(
            leadQuery,
            "l.created_at",
            leadDateAvailable,
            monthStart,
            nextMonthStart,
            counsellorId
        );

        dashboard.put("totalLeads", totalLeads);
        dashboard.put("todayLeads", todayLeads);
        dashboard.put("monthlyLeads", monthlyLeads);

        // =====================================
        // B. FOLLOW-UPS
        // =====================================

        Long totalFollowUps = null;
        Long todayFollowUps = null;
        Long monthlyFollowUps = null;
        Long uniqueLeadsFollowed = null;
        Long leadsWithoutFollowUp = null;

        String followUpJoin = null;

        if (followUpLeadColumn != null) {

            String followUpLeadFk =
                qi(followUpLeadColumn);

            followUpJoin =
                " FROM lead_follow_up f " +
                "JOIN leads l ON l.id = f." +
                followUpLeadFk +
                " WHERE l." + leadFk + " = ?";

            totalFollowUps = count(
                "SELECT COUNT(*)" + followUpJoin,
                counsellorId
            );

            uniqueLeadsFollowed = count(
                "SELECT COUNT(DISTINCT f." +
                followUpLeadFk + ")" + followUpJoin,
                counsellorId
            );

            leadsWithoutFollowUp = count(
                """
                SELECT COUNT(*)
                FROM leads l
                WHERE l.
                """ + leadFk + """
                 = ?
                AND NOT EXISTS (
                    SELECT 1
                    FROM lead_follow_up f
                    WHERE f.
                """ + followUpLeadFk + """
                 = l.id
                )
                """,
                counsellorId
            );

            boolean followUpDateAvailable =
                hasColumn("lead_follow_up", "created_at");

            String followUpBase =
                "SELECT COUNT(*)" + followUpJoin;

            todayFollowUps = dateCount(
                followUpBase,
                "f.created_at",
                followUpDateAvailable,
                todayStart,
                tomorrowStart,
                counsellorId
            );

            monthlyFollowUps = dateCount(
                followUpBase,
                "f.created_at",
                followUpDateAvailable,
                monthStart,
                nextMonthStart,
                counsellorId
            );
        }

        dashboard.put(
            "totalFollowUpCount",
            totalFollowUps
        );
        dashboard.put(
            "todayFollowUpCount",
            todayFollowUps
        );
        dashboard.put(
            "monthlyFollowUpCount",
            monthlyFollowUps
        );
        dashboard.put(
            "uniqueLeadsFollowed",
            uniqueLeadsFollowed
        );
        dashboard.put(
            "leadsWithoutFollowUp",
            leadsWithoutFollowUp
        );

        // =====================================
        // C. CONVERSIONS
        // =====================================

        Long conversionCount = null;
        Long todayConversion = null;
        Long monthlyConversion = null;
        Double conversionRate = null;

        if (hasColumn("leads", "status")) {

            String conversionQuery =
                leadQuery + " AND l.status = ?";

            conversionCount = count(
                conversionQuery,
                counsellorId,
                conversionStatus
            );

            conversionRate = percentage(
                conversionCount,
                totalLeads
            );

            boolean conversionDateAvailable =
                hasColumn("leads", "converted_at");

            todayConversion = dateCount(
                conversionQuery,
                "l.converted_at",
                conversionDateAvailable,
                todayStart,
                tomorrowStart,
                counsellorId,
                conversionStatus
            );

            monthlyConversion = dateCount(
                conversionQuery,
                "l.converted_at",
                conversionDateAvailable,
                monthStart,
                nextMonthStart,
                counsellorId,
                conversionStatus
            );
        }

        dashboard.put("conversionCount", conversionCount);
        dashboard.put("todayConversion", todayConversion);
        dashboard.put("monthlyConversion", monthlyConversion);
        dashboard.put("conversionRate", conversionRate);

        // =====================================
        // D. EMAILS
        // =====================================

        Long emailsSent = null;
        Long todayEmailsSent = null;
        Long monthlyEmailsSent = null;

        boolean emailLinked =
            followUpLeadColumn != null
            && emailFollowUpColumn != null
            && hasColumn("gmail_sender", "status");

        if (emailLinked) {

            String emailLead = "f." + qi(followUpLeadColumn);
            if (hasColumn("gmail_sender", "automatic_lead_id")) {
                emailLead = "COALESCE(" + emailLead + ", g.automatic_lead_id)";
            }
            String emailQuery =
                "SELECT COUNT(*) " +
                "FROM gmail_sender g " +
                "LEFT JOIN lead_follow_up f ON f.id = g." +
                qi(emailFollowUpColumn) + " " +
                "JOIN leads l ON l.id = " + emailLead + " " +
                "WHERE l." + leadFk + " = ? " +
                "AND g.status = ?";

            emailsSent = count(
                emailQuery,
                counsellorId,
                emailSuccessStatus
            );

            boolean emailDateAvailable =
                hasColumn("gmail_sender", "sent_at");

            todayEmailsSent = dateCount(
                emailQuery,
                "g.sent_at",
                emailDateAvailable,
                todayStart,
                tomorrowStart,
                counsellorId,
                emailSuccessStatus
            );

            monthlyEmailsSent = dateCount(
                emailQuery,
                "g.sent_at",
                emailDateAvailable,
                monthStart,
                nextMonthStart,
                counsellorId,
                emailSuccessStatus
            );
        }

        dashboard.put("emailsSent", emailsSent);
        dashboard.put("todayEmailsSent", todayEmailsSent);
        dashboard.put("monthlyEmailsSent", monthlyEmailsSent);

        return dashboard;
    }
}
