
package com.inetz.googlesheetleadsync.ai;

import com.inetz.googlesheetleadsync.entity.*;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Tuple;
import jakarta.persistence.criteria.*;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

@Service
public class LmsQueryExecutor {

    @PersistenceContext
    private EntityManager em;

    private static final int MAX_ROWS = 50;

    private static final Map<String, Class<?>> TABLES =
        Map.of(
            "leads", Lead.class,
            "counsellors", User.class,
            "lead_follow_up", LeadFollowUp.class,
            "gmail_sender", GmailSender.class
        );

    private static final Map<String, Set<String>> FIELDS =
        Map.of(
            "leads", Set.of(
                "id", "leadId", "name", "domain", "programType",
                "leadSource", "leadStage",
                "sheetName", "city", "college",
                "qualification", "learningMode",
                "createdAt", "leadCreatedAt",
                "assignedCounsellor.id",
                "assignedCounsellor.name"
            ),
            "counsellors", Set.of(
                "id", "name", "active",
                "autoAssignmentEnabled", "createdAt"
            ),
            "lead_follow_up", Set.of(
                "id", "type", "status", "outcome",
                "scheduledAt", "completedAt",
                "lead.id", "lead.name",
                "lead.domain", "lead.programType", "lead.leadStage",
                "assignedTo.id", "assignedTo.name"
            ),
            "gmail_sender", Set.of(
                "id", "subject", "status",
                "createdAt", "sentAt",
                "followUp.id", "followUp.lead.id",
                "followUp.lead.name",
                "followUp.lead.domain", "followUp.lead.programType",
                "automaticLead.id", "automaticLead.name", "automaticLead.domain", "automaticLead.programType"
            )
        );

    private static final Map<String, List<String>> DEFAULTS =
        Map.of(
            "leads", List.of(
                "id", "name", "domain", "programType",
                "leadStage", "leadSource"
            ),
            "counsellors", List.of(
                "id", "name", "active", "createdAt"
            ),
            "lead_follow_up", List.of(
                "id", "lead.name", "type",
                "status", "scheduledAt"
            ),
            "gmail_sender", List.of(
                "id", "followUp.lead.name",
                "subject", "status", "sentAt"
            )
        );

    private static final Set<String> OPERATIONS =
        Set.of("LIST", "COUNT", "GROUP");

    private static final Set<String> FILTER_OPERATORS =
        Set.of(
            "EQUALS", "NOT_EQUALS", "CONTAINS",
            "ON", "BEFORE", "AFTER",
            "IS_NULL", "IS_NOT_NULL"
        );

    private <T> List<T> safe(List<T> list) {
        return list == null ? List.of() : list;
    }

    private int rowLimit(Integer limit) {
        return limit == null
            ? 20
            : Math.max(1, Math.min(MAX_ROWS, limit));
    }

    @Transactional(readOnly = true)
    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('SUPER_ADMIN','ADMIN')")
    public String execute(LmsQueryPlan plan) {

        try {
            validate(plan);

            return switch (plan.operation()) {
                case "LIST" -> list(plan);
                case "COUNT" -> count(plan);
                case "GROUP" -> group(plan);
                default -> "Unsupported LMS operation.";
            };

        } catch (IllegalArgumentException ex) {
            return "Cannot answer this LMS question accurately: "
                + ex.getMessage();
        }
    }

    private void validateField(String table, String field) {

        Set<String> allowed = FIELDS.get(table);

        if (allowed == null || field == null ||
            !allowed.contains(field)) {
            throw new IllegalArgumentException(
                "Requested field is unavailable");
        }
    }

    private void validateFilters(
            String table,
            List<LmsQueryPlan.Filter> filters) {

        if (safe(filters).size() > 12) {
            throw new IllegalArgumentException(
                "Too many filters");
        }

        for (LmsQueryPlan.Filter filter : safe(filters)) {

            if (filter == null || filter.operator() == null) {
                throw new IllegalArgumentException(
                    "Invalid filter");
            }

            validateField(table, filter.field());

            if (!FILTER_OPERATORS.contains(
                    filter.operator())) {
                throw new IllegalArgumentException(
                    "Unsupported filter operator");
            }

            if (!filter.operator().equals("IS_NULL") &&
                !filter.operator().equals("IS_NOT_NULL") &&
                (filter.value() == null ||
                 filter.value().isBlank() ||
                 filter.value().length() > 200)) {
                throw new IllegalArgumentException(
                    "Missing filter value");
            }
        }
    }

    private String relationPath(String main, String related) {

        return switch (main + ":" + related) {

            case "leads:lead_follow_up" ->
                "lead.id";

            case "leads:gmail_sender" ->
                "followUp.lead.id";

            case "counsellors:leads" ->
                "assignedCounsellor.id";

            case "counsellors:lead_follow_up" ->
                "assignedTo.id";

            case "counsellors:gmail_sender" ->
                "followUp.assignedTo.id";

            case "lead_follow_up:gmail_sender" ->
                "followUp.id";

            default -> throw new IllegalArgumentException(
                "Requested table relationship is unavailable");
        };
    }

    private void validate(LmsQueryPlan plan) {

        if (plan == null || plan.table() == null ||
            plan.operation() == null ||
            !TABLES.containsKey(plan.table()) ||
            !OPERATIONS.contains(plan.operation())) {
            throw new IllegalArgumentException(
                "Invalid query operation or table");
        }

        validateFilters(plan.table(), plan.filters());

        if (safe(plan.relatedConditions()).size() > 6 ||
            safe(plan.metrics()).size() > 5) {
            throw new IllegalArgumentException(
                "Query is too complex");
        }

        for (LmsQueryPlan.RelatedCondition related :
                safe(plan.relatedConditions())) {

            if (related == null ||
                related.table() == null ||
                related.operator() == null ||
                !Set.of("EXISTS", "NOT_EXISTS")
                    .contains(related.operator())) {
                throw new IllegalArgumentException(
                    "Invalid related condition");
            }

            relationPath(plan.table(), related.table());
            validateFilters(
                related.table(), related.filters());
        }

        if (plan.sortDirection() != null &&
            !Set.of("ASC", "DESC")
                .contains(plan.sortDirection())) {
            throw new IllegalArgumentException(
                "Invalid sort direction");
        }

        if (plan.operation().equals("LIST")) {

            if (safe(plan.selectFields()).size() > 12) {
                throw new IllegalArgumentException(
                    "Too many selected fields");
            }

            for (String field : safe(plan.selectFields())) {
                validateField(plan.table(), field);
            }

            if (plan.sortBy() != null) {
                validateField(plan.table(), plan.sortBy());
            }

        } else if (!safe(plan.selectFields()).isEmpty()) {
            throw new IllegalArgumentException(
                "Selected fields are only for LIST");
        }

        if (plan.operation().equals("GROUP")) {

            validateField(plan.table(), plan.groupBy());

            for (LmsQueryPlan.Metric metric :
                    safe(plan.metrics())) {

                if (metric == null ||
                    metric.name() == null ||
                    metric.operation() == null ||
                    !metric.name().matches(
                        "[a-zA-Z][a-zA-Z0-9_]{0,39}") ||
                    !Set.of("COUNT_IF", "RATE")
                        .contains(metric.operation()) ||
                    safe(metric.filters()).isEmpty()) {
                    throw new IllegalArgumentException(
                        "Invalid calculated metric");
                }

                validateFilters(
                    plan.table(), metric.filters());
            }

            if (plan.sortBy() != null &&
                !plan.sortBy().equals("count") &&
                !plan.sortBy().equals(plan.groupBy())) {
                throw new IllegalArgumentException(
                    "Unsupported group sorting");
            }

        } else if (plan.groupBy() != null ||
                   !safe(plan.metrics()).isEmpty()) {
            throw new IllegalArgumentException(
                "Unexpected grouping or metrics");
        }

        if (plan.operation().equals("COUNT") &&
            plan.sortBy() != null) {
            throw new IllegalArgumentException(
                "COUNT cannot be sorted");
        }
    }

    private Path<?> path(
            From<?, ?> root,
            String field,
            Map<String, From<?, ?>> joins) {

        String[] parts = field.split("\\.");
        From<?, ?> current = root;
        String key = "";

        for (int i = 0; i < parts.length - 1; i++) {

            key = key.isEmpty()
                ? parts[i]
                : key + "." + parts[i];

            From<?, ?> parent = current;
            String attribute = parts[i];

            current = joins.computeIfAbsent(
                key,
                ignored -> parent.join(
                    attribute, JoinType.LEFT)
            );
        }

        return current.get(parts[parts.length - 1]);
    }

    private Object value(String raw, Class<?> type) {

        try {
            if (type == Long.class || type == long.class) {
                return Long.valueOf(raw);
            }

            if (type == Integer.class || type == int.class) {
                return Integer.valueOf(raw);
            }

            if (type == Boolean.class ||
                type == boolean.class) {

                if (!raw.equalsIgnoreCase("true") &&
                    !raw.equalsIgnoreCase("false")) {
                    throw new IllegalArgumentException();
                }

                return Boolean.valueOf(raw);
            }

            if (type == LocalDateTime.class) {
                return raw.length() == 10
                    ? LocalDate.parse(raw).atStartOfDay()
                    : LocalDateTime.parse(raw);
            }

            if (type != String.class) {
                throw new IllegalArgumentException();
            }

            return raw;

        } catch (RuntimeException ex) {
            throw new IllegalArgumentException(
                "Invalid value for the selected field");
        }
    }

    @SuppressWarnings("unchecked")
    private Predicate filter(
            CriteriaBuilder cb,
            From<?, ?> root,
            LmsQueryPlan.Filter condition,
            Map<String, From<?, ?>> joins) {

        Path<?> field = path(
            root, condition.field(), joins);

        String operator = condition.operator();

        if (operator.equals("IS_NULL")) {
            return cb.isNull(field);
        }

        if (operator.equals("IS_NOT_NULL")) {
            return cb.isNotNull(field);
        }

        String raw = condition.value().trim();
        Class<?> type = field.getJavaType();

        if (operator.equals("CONTAINS")) {

            if (type != String.class) {
                throw new IllegalArgumentException(
                    "CONTAINS requires text");
            }

            String escaped = raw.toLowerCase(Locale.ROOT)
                .replace("!", "!!")
                .replace("%", "!%")
                .replace("_", "!_");

            return cb.like(
                cb.lower(field.as(String.class)),
                "%" + escaped + "%",
                '!'
            );
        }

        if (operator.equals("ON") ||
            (type == LocalDateTime.class &&
             raw.length() == 10 &&
             Set.of("EQUALS", "NOT_EQUALS")
                 .contains(operator))) {

            if (type != LocalDateTime.class) {
                throw new IllegalArgumentException(
                    "ON requires a date field");
            }

            LocalDate date;

            try {
                date = LocalDate.parse(raw);
            } catch (RuntimeException ex) {
                throw new IllegalArgumentException(
                    "Invalid calendar date");
            }

            Expression<LocalDateTime> dateField =
                (Expression<LocalDateTime>) field;

            Predicate onDay = cb.and(
                cb.greaterThanOrEqualTo(
                    dateField, date.atStartOfDay()),
                cb.lessThan(
                    dateField,
                    date.plusDays(1).atStartOfDay())
            );

            return operator.equals("NOT_EQUALS")
                ? cb.not(onDay)
                : onDay;
        }

        Object converted = value(raw, type);

        if (operator.equals("EQUALS") ||
            operator.equals("NOT_EQUALS")) {

            Predicate equal = type == String.class
                ? cb.equal(
                    cb.lower(field.as(String.class)),
                    raw.toLowerCase(Locale.ROOT))
                : cb.equal(field, converted);

            return operator.equals("EQUALS")
                ? equal
                : cb.not(equal);
        }

        if (type != LocalDateTime.class) {
            throw new IllegalArgumentException(
                "BEFORE and AFTER require a date field");
        }

        Expression<LocalDateTime> dateField =
            (Expression<LocalDateTime>) field;

        LocalDateTime date = (LocalDateTime) converted;

        return switch (operator) {
            case "BEFORE" ->
                cb.lessThan(dateField, date);
            case "AFTER" ->
                cb.greaterThanOrEqualTo(dateField, date);
            default -> throw new IllegalArgumentException(
                "Unsupported comparison");
        };
    }

    private List<Predicate> filters(
            CriteriaBuilder cb,
            From<?, ?> root,
            List<LmsQueryPlan.Filter> conditions,
            Map<String, From<?, ?>> joins) {

        List<Predicate> result = new ArrayList<>();

        for (LmsQueryPlan.Filter condition : safe(conditions)) {
            result.add(
                filter(cb, root, condition, joins));
        }

        return result;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private Root<?> root(
            CriteriaQuery<?> query, String table) {

        return query.from(
            (Class) TABLES.get(table));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private Predicate related(
            CriteriaBuilder cb,
            CriteriaQuery<?> query,
            Root<?> main,
            String mainTable,
            LmsQueryPlan.RelatedCondition condition) {

        Subquery<Integer> sub =
            query.subquery(Integer.class);

        Root<?> relatedRoot = sub.from(
            (Class) TABLES.get(condition.table())
        );

        Map<String, From<?, ?>> joins = new HashMap<>();

        List<Predicate> predicates = new ArrayList<>();

        Predicate relationship = cb.equal(
                path(
                    relatedRoot,
                    relationPath(
                        mainTable, condition.table()),
                    joins),
                main.get("id")
        );
        if (condition.table().equals("gmail_sender")) {
            if (mainTable.equals("leads")) {
                relationship = cb.or(relationship, cb.equal(
                    path(relatedRoot, "automaticLead.id", joins), main.get("id")
                ));
            } else if (mainTable.equals("counsellors")) {
                relationship = cb.or(relationship, cb.equal(
                    relatedRoot.get("automaticCounsellorId"), main.get("id")
                ));
            }
        }
        predicates.add(relationship);

        predicates.addAll(
            filters(
                cb,
                relatedRoot,
                condition.filters(),
                joins)
        );

        sub.select(cb.literal(1));

        sub.where(
            predicates.toArray(new Predicate[0])
        );

        Predicate exists = cb.exists(sub);

        return condition.operator().equals("EXISTS")
            ? exists
            : cb.not(exists);
    }

    private Predicate[] conditions(
            CriteriaBuilder cb,
            CriteriaQuery<?> query,
            Root<?> root,
            LmsQueryPlan plan,
            Map<String, From<?, ?>> joins) {

        List<Predicate> all = filters(
            cb, root, plan.filters(), joins);

        if (plan.table().equals("counsellors")) {
            all.add(cb.equal(root.get("role"), Role.COUNSELLOR));
        }

        for (LmsQueryPlan.RelatedCondition r :
                safe(plan.relatedConditions())) {

            all.add(
                related(cb, query, root, plan.table(), r)
            );
        }

        return all.toArray(new Predicate[0]);
    }

    private String list(LmsQueryPlan plan) {

        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<Tuple> query =
            cb.createTupleQuery();

        Root<?> root = root(query, plan.table());
        Map<String, From<?, ?>> joins = new HashMap<>();

        List<String> columns =
            safe(plan.selectFields()).isEmpty()
                ? DEFAULTS.get(plan.table())
                : safe(plan.selectFields())
                    .stream().distinct().toList();

        List<Selection<?>> selections =
            new ArrayList<>();

        for (int i = 0; i < columns.size(); i++) {
            selections.add(
                path(root, columns.get(i), joins)
                    .alias("col" + i)
            );
        }

        query.multiselect(selections);

        query.where(
            conditions(cb, query, root, plan, joins)
        );

        if (plan.sortBy() == null) {

            query.orderBy(
                cb.desc(root.get("id")));

        } else {

            Path<?> sorting = path(
                root, plan.sortBy(), joins);

            query.orderBy(
                "ASC".equals(plan.sortDirection())
                    ? cb.asc(sorting)
                    : cb.desc(sorting)
            );
        }

        List<Tuple> rows = em.createQuery(query)
            .setMaxResults(rowLimit(plan.limit()))
            .setHint(
                "jakarta.persistence.query.timeout", 5000)
            .getResultList();

        if (rows.isEmpty()) {
            return "No matching records were found in "
                + plan.table() + ".";
        }

        StringBuilder result = new StringBuilder();

        result.append("Matching ")
            .append(plan.table())
            .append(" records:\n");

        int index = 1;

        for (Tuple tuple : rows) {

            result.append("\n")
                .append(index++)
                .append(". ");

            for (int i = 0; i < columns.size(); i++) {

                if (i > 0) {
                    result.append(" | ");
                }

                result.append(columns.get(i))
                    .append(": ")
                    .append(format(
                        tuple.get("col" + i)));
            }
        }

        if (rows.size() >= rowLimit(plan.limit())) {
            result.append(
                "\nResults may be limited. "
                + "Use additional filters for a smaller set.");
        }

        return result.toString();
    }

    private String count(LmsQueryPlan plan) {

        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<Long> query =
            cb.createQuery(Long.class);

        Root<?> root = root(query, plan.table());
        Map<String, From<?, ?>> joins = new HashMap<>();

        query.select(cb.count(root));

        query.where(
            conditions(cb, query, root, plan, joins)
        );

        long total = em.createQuery(query)
            .setHint(
                "jakarta.persistence.query.timeout", 5000)
            .getSingleResult();

        return "There are " + total
            + " matching records in "
            + plan.table() + ".";
    }

    @SuppressWarnings("unchecked")
    private String group(LmsQueryPlan plan) {

        CriteriaBuilder cb = em.getCriteriaBuilder();
        CriteriaQuery<Tuple> query =
            cb.createTupleQuery();

        Root<?> root = root(query, plan.table());
        Map<String, From<?, ?>> joins = new HashMap<>();

        Path<?> grouped = path(
            root, plan.groupBy(), joins);

        Expression<Long> total = cb.count(root);

        List<Selection<?>> selections =
            new ArrayList<>();

        selections.add(
            grouped.alias("groupValue"));
        selections.add(
            total.alias("total"));

        List<LmsQueryPlan.Metric> metrics =
            safe(plan.metrics());

        for (int i = 0; i < metrics.size(); i++) {

            LmsQueryPlan.Metric metric = metrics.get(i);

            List<Predicate> matches = filters(
                cb, root, metric.filters(), joins);

            Expression<Long> matchingCount =
                cb.sum(
                    cb.<Long>selectCase()
                        .when(
                            cb.and(matches.toArray(
                                new Predicate[0])),
                            1L
                        )
                        .otherwise(0L)
                );

            selections.add(
                matchingCount.alias("metric" + i)
            );
        }

        query.multiselect(selections);

        query.where(
            conditions(cb, query, root, plan, joins)
        );

        query.groupBy(grouped);

        if (plan.sortBy() == null ||
            plan.sortBy().equals("count")) {

            query.orderBy(
                "ASC".equals(plan.sortDirection())
                    ? cb.asc(total)
                    : cb.desc(total));

        } else {

            query.orderBy(
                "ASC".equals(plan.sortDirection())
                    ? cb.asc(grouped)
                    : cb.desc(grouped));
        }

        List<Tuple> rows = em.createQuery(query)
            .setMaxResults(rowLimit(plan.limit()))
            .setHint(
                "jakarta.persistence.query.timeout", 5000)
            .getResultList();

        if (rows.isEmpty()) {
            return "No matching data is available "
                + "for this business analysis.";
        }

        StringBuilder result = new StringBuilder();

        result.append("Business analysis grouped by ")
            .append(plan.groupBy())
            .append(":\n");

        for (Tuple tuple : rows) {

            String name = format(
                tuple.get("groupValue"));

            long count = ((Number)
                tuple.get("total")).longValue();

            result.append("\n")
                .append(name)
                .append(": ")
                .append(count)
                .append(" record(s)");

            for (int i = 0; i < metrics.size(); i++) {

                LmsQueryPlan.Metric metric =
                    metrics.get(i);

                Object raw =
                    tuple.get("metric" + i);

                long matched = raw == null
                    ? 0
                    : ((Number) raw).longValue();

                result.append(" | ")
                    .append(metric.name())
                    .append(": ");

                if (metric.operation().equals("RATE")) {

                    double rate = count == 0
                        ? 0
                        : Math.round(
                            matched * 10000.0 / count)
                          / 100.0;

                    result.append(rate)
                        .append("% (")
                        .append(matched)
                        .append("/")
                        .append(count)
                        .append(")");

                } else {

                    result.append(matched);
                }
            }
        }

        return result.toString();
    }

    private String format(Object value) {

        if (value == null) {
            return "Not recorded";
        }

        if (value instanceof LocalDateTime date) {
            return date.format(
                DateTimeFormatter.ofPattern(
                    "dd-MM-yyyy hh:mm a"));
        }

        return String.valueOf(value);
    }
}
