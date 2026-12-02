
package com.inetz.googlesheetleadsync.serviceimpl;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;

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
