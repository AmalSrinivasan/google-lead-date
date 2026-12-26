
package com.inetz.googlesheetleadsync.serviceimpl;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.YearMonth;
import java.time.Year;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.inetz.googlesheetleadsync.service.DashboardService;

@Service
@Transactional(readOnly = true)
public class DashboardServiceImpl implements DashboardService {

    private final JdbcTemplate jdbc;

    @Value("${app.dashboard.conversion-status:ENROLLED}")
    private String conversionStatus;

    @Value("${app.dashboard.email-success-status:SENT}")
    private String emailSuccessStatus;

    @Value("${app.dashboard.timezone:Asia/Kolkata}")
    private String timezone;

    public DashboardServiceImpl(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public Map<String, Object> getSummary(String period, String value) {
        String selected = period.toLowerCase(Locale.ROOT);
        LocalDate today = LocalDate.now(ZoneId.of(timezone));
        LocalDate start;
        LocalDate end;
        try {
            switch (selected) {
                case "all" -> { start = null; end = null; }
                case "today" -> { start = today; end = today.plusDays(1); }
                case "this_month" -> { start = today.withDayOfMonth(1); end = start.plusMonths(1); }
                case "this_year" -> { start = today.withDayOfYear(1); end = start.plusYears(1); }
                case "date" -> { start = LocalDate.parse(value); end = start.plusDays(1); }
                case "month" -> { start = YearMonth.parse(value).atDay(1); end = start.plusMonths(1); }
                case "year" -> { start = Year.parse(value).atDay(1); end = start.plusYears(1); }
                default -> throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid period");
            }
        } catch (DateTimeParseException | NullPointerException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Provide value as YYYY-MM-DD, YYYY-MM, or YYYY for the selected period");
        }
        LocalDateTime from = start == null ? null : start.atStartOfDay();
        LocalDateTime to = end == null ? null : end.atStartOfDay();
        String leadRange = from == null ? "" : " WHERE created_at >= ? AND created_at < ?";
        Object[] args = from == null ? new Object[0] : new Object[]{from, to};
        long leads = count("SELECT COUNT(*) FROM leads" + leadRange, args);
        long followUps = count("SELECT COUNT(*) FROM lead_follow_up" + leadRange, args);
        long emails = from == null
            ? count("SELECT COUNT(*) FROM gmail_sender WHERE status = ?", emailSuccessStatus)
            : count("SELECT COUNT(*) FROM gmail_sender WHERE status = ? AND sent_at >= ? AND sent_at < ?", emailSuccessStatus, from, to);

        Map<String, Long> programs = new LinkedHashMap<>();
        Map<String, Long> sources = new LinkedHashMap<>();
        jdbc.query("SELECT program_type, lead_source FROM leads" + leadRange, row -> {
            String program = programCategory(row.getString("program_type") == null ? null : row.getString("program_type").trim().toLowerCase(Locale.ROOT));
            String source = sourceCategory(row.getString("lead_source") == null ? null : row.getString("lead_source").trim().toLowerCase(Locale.ROOT));
            if (program != null && !program.isBlank()) programs.merge(program, 1L, Long::sum);
            if (source != null && !source.isBlank()) sources.merge(source, 1L, Long::sum);
        }, args);
        Long conversions = null;
        if (hasColumn("leads", "lead_stage")) {
            if (from == null) {
                conversions = count("SELECT COUNT(*) FROM leads WHERE UPPER(TRIM(lead_stage)) = UPPER(?)", conversionStatus);
            } else if (hasColumn("leads", "converted_at")) {
                conversions = count("SELECT COUNT(*) FROM leads WHERE UPPER(TRIM(lead_stage)) = UPPER(?) AND converted_at >= ? AND converted_at < ?", conversionStatus, from, to);
            }
        }
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("period", selected);
        result.put("startDate", start);
        result.put("endDateExclusive", end);
        result.put("timezone", timezone);
        result.put("totalLeads", leads);
        result.put("totalFollowUps", followUps);
        result.put("emailsSent", emails);
        result.put("conversionCount", conversions);
        result.put("byProgramType", programs);
        result.put("bySource", sources);
        return result;
    }

    @Override
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public Map<String, LeadCounts> getLeadBreakdown() {
        LocalDate today = LocalDate.now(ZoneId.of(timezone));
        LocalDate yearStart = today.withDayOfYear(1);
        LeadCounts todayCounts = emptyLeadCounts();
        LeadCounts monthCounts = emptyLeadCounts();
        LeadCounts yearCounts = emptyLeadCounts();

        jdbc.query("""
            SELECT LOWER(TRIM(program_type)) AS program_type,
                   LOWER(TRIM(lead_source)) AS lead_source,
                   SUM(CASE WHEN created_at >= ? AND created_at < ? THEN 1 ELSE 0 END) AS today_count,
                   SUM(CASE WHEN created_at >= ? AND created_at < ? THEN 1 ELSE 0 END) AS month_count,
                   COUNT(*) AS year_count
            FROM leads
            WHERE created_at >= ? AND created_at < ?
            GROUP BY LOWER(TRIM(program_type)), LOWER(TRIM(lead_source))
            """,
            row -> {
                String program = programCategory(row.getString("program_type"));
                String source = sourceCategory(row.getString("lead_source"));
                addLeadCounts(todayCounts, program, source, row.getLong("today_count"));
                addLeadCounts(monthCounts, program, source, row.getLong("month_count"));
                addLeadCounts(yearCounts, program, source, row.getLong("year_count"));
            },
            today.atStartOfDay(), today.plusDays(1).atStartOfDay(),
            today.withDayOfMonth(1).atStartOfDay(), today.withDayOfMonth(1).plusMonths(1).atStartOfDay(),
            yearStart.atStartOfDay(), yearStart.plusYears(1).atStartOfDay());

        return Map.of("today", todayCounts, "thisMonth", monthCounts, "thisYear", yearCounts);
    }

    private LeadCounts emptyLeadCounts() {
        Map<String, Long> programs = new LinkedHashMap<>();
        List.of("course", "internship", "certificate", "project").forEach(key -> programs.put(key, 0L));
        Map<String, Long> sources = new LinkedHashMap<>();
        List.of("meta", "whatsapp", "website", "call", "mail").forEach(key -> sources.put(key, 0L));
        return new LeadCounts(programs, sources);
    }

    private String programCategory(String program) {
        if ("certification".equals(program)) return "certificate";
        if ("intern".equals(program)) return "internship";
        return program;
    }

    private String sourceCategory(String source) {
        if (source == null) return null;
        return switch (source) {
            case "facebook", "instagram" -> "meta";
            case "internshipsite" -> "website";
            case "email", "gmail" -> "mail";
            default -> source;
        };
    }

    private void addLeadCounts(LeadCounts counts, String program, String source, long count) {
        counts.byProgramType().computeIfPresent(program, (key, total) -> total + count);
        counts.bySource().computeIfPresent(source, (key, total) -> total + count);
    }

    // COMMON COUNT METHOD
    private long count(String sql, Object... params) {

        Long result = jdbc.queryForObject(
            sql,
            Long.class,
            params
        );

        return result == null ? 0L : result;
    }

    // CHECK WHETHER A COLUMN EXISTS
    private boolean hasColumn(String table, String column) {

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

    // CALCULATE COUNTS BETWEEN TWO DATES
    // Returns null if the date column is unavailable.
    private Long dateCount(
            String table,
            String dateColumn,
            LocalDateTime from,
            LocalDateTime to) {

        if (!hasColumn(table, dateColumn)) {
            return null;
        }

        // Table/column names are fixed internally,
        // never supplied by API users.
        return count(
            "SELECT COUNT(*) FROM " + table +
            " WHERE " + dateColumn + " >= ?" +
            " AND " + dateColumn + " < ?",
            from,
            to
        );
    }

    // PERCENTAGE CALCULATION
    private double percentage(long converted, long total) {

        if (total == 0) {
            return 0.0;
        }

        return Math.round(
            converted * 10000.0 / total
        ) / 100.0;
    }

    @Override
    @PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public Map<String, Object> getOverview() {

        // BUSINESS DATE RANGE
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

        // ====================================
        // 1. LEAD COUNTS
        // ====================================

        long totalLeads = count(
            "SELECT COUNT(*) FROM leads"
        );

        Long todayLeads = dateCount(
            "leads",
            "created_at",
            todayStart,
            tomorrowStart
        );

        Long monthLeads = dateCount(
            "leads",
            "created_at",
            monthStart,
            nextMonthStart
        );

        // ====================================
        // 2. FOLLOW-UP COUNTS
        // ====================================

        long totalFollowUps = count(
            "SELECT COUNT(*) FROM lead_follow_up"
        );

        Long todayFollowUps = dateCount(
            "lead_follow_up",
            "created_at",
            todayStart,
            tomorrowStart
        );

        Long monthFollowUps = dateCount(
            "lead_follow_up",
            "created_at",
            monthStart,
            nextMonthStart
        );

        // ====================================
        // 3. CONVERSION COUNTS
        // ====================================

        boolean hasLeadStatus =
            hasColumn("leads", "status");

        boolean hasConversionDate =
            hasColumn("leads", "converted_at");

        Long totalConversions = null;
        Long todayConversions = null;
        Long monthConversions = null;
        Double conversionRate = null;

        if (hasLeadStatus) {

            totalConversions = count(
                """
                SELECT COUNT(*)
                FROM leads
                WHERE status = ?
                """,
                conversionStatus
            );

            conversionRate = percentage(
                totalConversions,
                totalLeads
            );

            if (hasConversionDate) {

                todayConversions = count(
                    """
                    SELECT COUNT(*)
                    FROM leads
                    WHERE status = ?
                      AND converted_at >= ?
                      AND converted_at < ?
                    """,
                    conversionStatus,
                    todayStart,
                    tomorrowStart
                );

                monthConversions = count(
                    """
                    SELECT COUNT(*)
                    FROM leads
                    WHERE status = ?
                      AND converted_at >= ?
                      AND converted_at < ?
                    """,
                    conversionStatus,
                    monthStart,
                    nextMonthStart
                );
            }
        }

        // ====================================
        // 4. EMAIL COUNTS
        // ====================================

        boolean hasEmailStatus =
            hasColumn("gmail_sender", "status");

        boolean hasSentDate =
            hasColumn("gmail_sender", "sent_at");

        Long totalEmailsSent = null;
        Long todayEmailsSent = null;
        Long monthEmailsSent = null;

        if (hasEmailStatus) {

            totalEmailsSent = count(
                """
                SELECT COUNT(*)
                FROM gmail_sender
                WHERE status = ?
                """,
                emailSuccessStatus
            );

            if (hasSentDate) {

                todayEmailsSent = count(
                    """
                    SELECT COUNT(*)
                    FROM gmail_sender
                    WHERE status = ?
                      AND sent_at >= ?
                      AND sent_at < ?
                    """,
                    emailSuccessStatus,
                    todayStart,
                    tomorrowStart
                );

                monthEmailsSent = count(
                    """
                    SELECT COUNT(*)
                    FROM gmail_sender
                    WHERE status = ?
                      AND sent_at >= ?
                      AND sent_at < ?
                    """,
                    emailSuccessStatus,
                    monthStart,
                    nextMonthStart
                );
            }
        }

        // ====================================
        // 5. FINAL DASHBOARD RESPONSE
        // ====================================

        Map<String, Object> dashboard =
            new LinkedHashMap<>();

        dashboard.put("totalLeads", totalLeads);
        dashboard.put("todayLeads", todayLeads);
        dashboard.put("monthLeads", monthLeads);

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
            monthFollowUps
        );

        dashboard.put(
            "conversionCount",
            totalConversions
        );

        dashboard.put(
            "todayConversion",
            todayConversions
        );

        dashboard.put(
            "monthlyConversion",
            monthConversions
        );

        dashboard.put(
            "conversionRate",
            conversionRate
        );

        dashboard.put(
            "emailsSent",
            totalEmailsSent
        );

        dashboard.put(
            "todayEmailsSent",
            todayEmailsSent
        );

        dashboard.put(
            "monthlyEmailsSent",
            monthEmailsSent
        );

        return dashboard;
    }
}
