package run.halo.app.extension.storage;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Map;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.core.convert.ConversionService;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Component;
import org.springframework.util.Assert;
import org.springframework.util.CollectionUtils;
import run.halo.app.extension.ListOptions;
import run.halo.app.extension.PageRequest;
import run.halo.app.extension.index.query.Condition;
import run.halo.app.extension.index.query.ConditionDispatcher;
import run.halo.app.extension.index.query.Queries;

/**
 * Translates Halo's {@link ListOptions} ({@link Condition}), {@link Sort}, and {@link PageRequest} into portable
 * parameterized SQL targeting a {@link RelationalEntityMapping} and {@link LabelStorageStrategy}.
 *
 * <p>Preserves semantic parity with Halo's in-memory {@code QueryVisitor} and {@code DefaultIndexEngine} across H2,
 * MySQL, MariaDB, and PostgreSQL (including NULL handling, string case sensitivity, label semantics, and NULLS FIRST
 * sorting with a stable {@code name ASC} tie-breaker).
 */
@Component
public class SqlQueryTranslator {

    private static final String TABLE_ALIAS = "t";

    private static final String OWNER_NAME_EXPR = TABLE_ALIAS + "." + RelationalEntityMapping.COL_NAME;

    private final LabelStorageStrategy labelStorage;

    private final ConversionService conversionService;

    public SqlQueryTranslator(LabelStorageStrategy labelStorage, ConversionService conversionService) {
        this.labelStorage = labelStorage;
        this.conversionService = conversionService;
    }

    public record SqlQuery(String sql, SqlBindings bindings) {}

    public SqlQuery buildSelectEntities(
            RelationalEntityMapping<?> mapping,
            @Nullable ListOptions options,
            @Nullable Sort sort,
            @Nullable Integer limit,
            @Nullable Long offset) {
        var columns = buildSelectColumnList(mapping);
        return buildSelect(mapping, columns, options, sort, limit, offset);
    }

    public SqlQuery buildSelectNames(
            RelationalEntityMapping<?> mapping,
            @Nullable ListOptions options,
            @Nullable Sort sort,
            @Nullable Integer limit,
            @Nullable Long offset) {
        return buildSelect(mapping, OWNER_NAME_EXPR, options, sort, limit, offset);
    }

    public SqlQuery buildCount(RelationalEntityMapping<?> mapping, @Nullable ListOptions options) {
        var bindings = new SqlBindings();
        var whereClause = translateWhere(mapping, options, bindings);
        var sql = new StringBuilder("SELECT COUNT(*) FROM ")
                .append(mapping.tableName())
                .append(' ')
                .append(TABLE_ALIAS);
        if (whereClause != null) {
            sql.append(" WHERE ").append(whereClause);
        }
        return new SqlQuery(sql.toString(), bindings);
    }

    public SqlQuery buildSelectPage(
            RelationalEntityMapping<?> mapping, @Nullable ListOptions options, PageRequest page, boolean namesOnly) {
        int pageSize = page.getPageSize();
        Integer limit = null;
        Long offset = null;
        if (pageSize > 0) {
            limit = pageSize;
            offset = Math.max(0L, ((long) page.getPageNumber() - 1L) * pageSize);
        }
        var sort = page.getSort();
        return namesOnly
                ? buildSelectNames(mapping, options, sort, limit, offset)
                : buildSelectEntities(mapping, options, sort, limit, offset);
    }

    private SqlQuery buildSelect(
            RelationalEntityMapping<?> mapping,
            String selectExpr,
            @Nullable ListOptions options,
            @Nullable Sort sort,
            @Nullable Integer limit,
            @Nullable Long offset) {
        var bindings = new SqlBindings();
        var whereClause = translateWhere(mapping, options, bindings);
        var orderByClause = translateSort(mapping, sort);

        var sql = new StringBuilder("SELECT ")
                .append(selectExpr)
                .append(" FROM ")
                .append(mapping.tableName())
                .append(' ')
                .append(TABLE_ALIAS);
        if (whereClause != null) {
            sql.append(" WHERE ").append(whereClause);
        }
        if (orderByClause != null) {
            sql.append(" ORDER BY ").append(orderByClause);
        }
        if (limit != null) {
            sql.append(" LIMIT ").append(bindings.add(limit));
            if (offset != null && offset > 0) {
                sql.append(" OFFSET ").append(bindings.add(offset));
            }
        }
        return new SqlQuery(sql.toString(), bindings);
    }

    private String buildSelectColumnList(RelationalEntityMapping<?> mapping) {
        var cols = new ArrayList<String>(RelationalEntityMapping.METADATA_COLUMNS.size()
                + mapping.entityColumns().size());
        for (var col : RelationalEntityMapping.METADATA_COLUMNS) {
            cols.add(TABLE_ALIAS + "." + col);
        }
        for (var colSpec : mapping.entityColumns()) {
            cols.add(TABLE_ALIAS + "." + colSpec.columnName());
        }
        return String.join(", ", cols);
    }

    private @Nullable String translateWhere(
            RelationalEntityMapping<?> mapping, @Nullable ListOptions options, SqlBindings bindings) {
        if (options == null) {
            return null;
        }
        var condition = options.toCondition();
        var predicate = translateCondition(mapping, condition, bindings);
        if ("1 = 1".equals(predicate)) {
            return null;
        }
        return predicate;
    }

    String translateCondition(RelationalEntityMapping<?> mapping, Condition condition, SqlBindings bindings) {
        var fields = mapping.allFieldMappings();
        var resourceType = mapping.resourceType();
        var handler = new SqlConditionHandler(fields, resourceType, bindings);
        return ConditionDispatcher.dispatch(condition, handler);
    }

    private @Nullable String translateSort(RelationalEntityMapping<?> mapping, @Nullable Sort sort) {
        var fields = mapping.allFieldMappings();
        var clauses = new ArrayList<String>();
        boolean includesNameSort = false;
        if (sort != null && sort.isSorted()) {
            for (var order : sort) {
                var property = order.getProperty();
                var field = resolveField(fields, property);
                boolean desc = order.isDescending();
                String dir = desc ? "DESC" : "ASC";
                if ("metadata.name".equals(property)) {
                    includesNameSort = true;
                }
                switch (field) {
                    case FieldMapping.ColumnField cf -> {
                        var colExpr = TABLE_ALIAS + "." + cf.columnName();
                        if (cf.nullable()) {
                            // Align with DefaultIndexEngine.compareSortKeys (NULLS FIRST for ASC, NULLS LAST for DESC)
                            // using ANSI CASE expression for identical behavior across H2, MySQL, MariaDB, PostgreSQL.
                            clauses.add("(CASE WHEN " + colExpr + " IS NULL THEN 0 ELSE 1 END) " + dir);
                        }
                        clauses.add(colExpr + " " + dir);
                    }
                    case FieldMapping.ComputedField computed -> {
                        if (computed.sortRenderer() == null) {
                            throw new UnsupportedOperationException("Field does not support sorting: " + property);
                        }
                        clauses.add(computed.sortRenderer().apply(desc));
                    }
                    case FieldMapping.MultiValueTableField ignored ->
                        throw new UnsupportedOperationException(
                                "Multi-value field does not support SQL sorting: " + property);
                }
            }
        }
        // Append stable primary-key tie-breaker (matching DefaultIndexEngine.buildComparator).
        if (!includesNameSort) {
            clauses.add(OWNER_NAME_EXPR + " ASC");
        }
        return String.join(", ", clauses);
    }

    private FieldMapping resolveField(Map<String, FieldMapping> fields, String fieldName) {
        var field = fields.get(fieldName);
        if (field == null) {
            throw new IllegalArgumentException("No field mapping found with name: " + fieldName);
        }
        return field;
    }

    private Object convertValue(Class<?> targetType, Object rawValue) {
        Assert.notNull(rawValue, "Query value must not be null");
        if (targetType.isInstance(rawValue)) {
            return rawValue;
        }
        if (targetType == java.time.Instant.class && rawValue instanceof String str) {
            return java.time.Instant.parse(str);
        }
        if (!conversionService.canConvert(rawValue.getClass(), targetType)) {
            throw new IllegalArgumentException("Cannot convert key: " + rawValue + " to type: " + targetType);
        }
        var converted = conversionService.convert(rawValue, targetType);
        if (converted == null) {
            throw new IllegalArgumentException("Converted key is null for: " + rawValue + " to type: " + targetType);
        }
        return converted;
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private final class SqlConditionHandler implements ConditionDispatcher.ConditionHandler<String> {

        private final Map<String, FieldMapping> fields;

        private final String resourceType;

        private final SqlBindings bindings;

        SqlConditionHandler(Map<String, FieldMapping> fields, String resourceType, SqlBindings bindings) {
            this.fields = fields;
            this.resourceType = resourceType;
            this.bindings = bindings;
        }

        @Override
        public String onEmpty() {
            return "1 = 1";
        }

        @Override
        public String onNone() {
            return "1 = 0";
        }

        @Override
        public String onAnd(Condition left, Condition right) {
            var leftSql = ConditionDispatcher.dispatch(left, this);
            var rightSql = ConditionDispatcher.dispatch(right, this);
            if ("1 = 1".equals(leftSql)) {
                return rightSql;
            }
            if ("1 = 1".equals(rightSql)) {
                return leftSql;
            }
            if ("1 = 0".equals(leftSql) || "1 = 0".equals(rightSql)) {
                return "1 = 0";
            }
            return "(" + leftSql + " AND " + rightSql + ")";
        }

        @Override
        public String onOr(Condition left, Condition right) {
            var leftSql = ConditionDispatcher.dispatch(left, this);
            var rightSql = ConditionDispatcher.dispatch(right, this);
            if ("1 = 1".equals(leftSql) || "1 = 1".equals(rightSql)) {
                return "1 = 1";
            }
            if ("1 = 0".equals(leftSql)) {
                return rightSql;
            }
            if ("1 = 0".equals(rightSql)) {
                return leftSql;
            }
            return "(" + leftSql + " OR " + rightSql + ")";
        }

        @Override
        public String onEqual(String fieldName, Object key) {
            return switch (resolveField(fields, fieldName)) {
                case FieldMapping.ColumnField cf -> {
                    var val = cf.normalize(convertValue(cf.valueType(), key));
                    yield TABLE_ALIAS + "." + cf.columnName() + " = " + bindings.add(val);
                }
                case FieldMapping.MultiValueTableField mv -> {
                    var val = mv.normalize(convertValue(mv.valueType(), key));
                    yield "EXISTS (SELECT 1 FROM " + mv.joinTable() + " mv WHERE mv." + mv.ownerColumn() + " = "
                            + OWNER_NAME_EXPR + " AND mv." + mv.valueColumn() + " = " + bindings.add(val) + ")";
                }
                case FieldMapping.ComputedField computed ->
                    computed.predicateRenderer().render(TABLE_ALIAS, Queries.equal(fieldName, key), bindings);
            };
        }

        @Override
        public String onNotEqual(String fieldName, Object key) {
            return switch (resolveField(fields, fieldName)) {
                case FieldMapping.ColumnField cf -> {
                    var val = cf.normalize(convertValue(cf.valueType(), key));
                    // SQL `col <> :v` naturally excludes NULL rows, matching SingleValueIndex.notEqual.
                    yield TABLE_ALIAS + "." + cf.columnName() + " <> " + bindings.add(val);
                }
                case FieldMapping.MultiValueTableField mv -> {
                    var val = mv.normalize(convertValue(mv.valueType(), key));
                    yield "(EXISTS (SELECT 1 FROM " + mv.joinTable() + " mv WHERE mv." + mv.ownerColumn() + " = "
                            + OWNER_NAME_EXPR + ") AND NOT EXISTS (SELECT 1 FROM " + mv.joinTable()
                            + " mv WHERE mv." + mv.ownerColumn() + " = " + OWNER_NAME_EXPR
                            + " AND mv." + mv.valueColumn() + " = " + bindings.add(val) + "))";
                }
                case FieldMapping.ComputedField computed ->
                    computed.predicateRenderer().render(TABLE_ALIAS, Queries.notEqual(fieldName, key), bindings);
            };
        }

        @Override
        public String onIn(String fieldName, Collection<Object> keys) {
            var field = resolveField(fields, fieldName);
            if (CollectionUtils.isEmpty(keys)) {
                return "1 = 0";
            }
            return switch (field) {
                case FieldMapping.ColumnField cf -> {
                    var converted = keys.stream()
                            .map(k -> cf.normalize(convertValue(cf.valueType(), k)))
                            .distinct()
                            .collect(Collectors.toList());
                    yield TABLE_ALIAS + "." + cf.columnName() + " IN (" + bindings.addAll(converted) + ")";
                }
                case FieldMapping.MultiValueTableField mv -> {
                    var converted = keys.stream()
                            .map(k -> mv.normalize(convertValue(mv.valueType(), k)))
                            .distinct()
                            .collect(Collectors.toList());
                    yield "EXISTS (SELECT 1 FROM " + mv.joinTable() + " mv WHERE mv." + mv.ownerColumn() + " = "
                            + OWNER_NAME_EXPR + " AND mv." + mv.valueColumn() + " IN ("
                            + bindings.addAll(converted) + "))";
                }
                case FieldMapping.ComputedField computed ->
                    computed.predicateRenderer().render(TABLE_ALIAS, Queries.in(fieldName, keys), bindings);
            };
        }

        @Override
        public String onNotIn(String fieldName, Collection<Object> keys) {
            return switch (resolveField(fields, fieldName)) {
                case FieldMapping.ColumnField cf -> {
                    if (CollectionUtils.isEmpty(keys)) {
                        // Matches SingleValueIndex.notIn(empty) -> empty set
                        yield "1 = 0";
                    }
                    var converted = keys.stream()
                            .map(k -> cf.normalize(convertValue(cf.valueType(), k)))
                            .distinct()
                            .collect(Collectors.toList());
                    yield TABLE_ALIAS + "." + cf.columnName() + " NOT IN (" + bindings.addAll(converted) + ")";
                }
                case FieldMapping.MultiValueTableField mv -> {
                    if (CollectionUtils.isEmpty(keys)) {
                        // Matches MultiValueIndex.notIn(empty) -> all()
                        yield "1 = 1";
                    }
                    var converted = keys.stream()
                            .map(k -> mv.normalize(convertValue(mv.valueType(), k)))
                            .distinct()
                            .collect(Collectors.toList());
                    yield "(EXISTS (SELECT 1 FROM " + mv.joinTable() + " mv WHERE mv." + mv.ownerColumn() + " = "
                            + OWNER_NAME_EXPR + ") AND NOT EXISTS (SELECT 1 FROM " + mv.joinTable()
                            + " mv WHERE mv." + mv.ownerColumn() + " = " + OWNER_NAME_EXPR
                            + " AND mv." + mv.valueColumn() + " IN (" + bindings.addAll(converted) + ")))";
                }
                case FieldMapping.ComputedField computed ->
                    computed.predicateRenderer()
                            .render(TABLE_ALIAS, Queries.in(fieldName, keys).not(), bindings);
            };
        }

        @Override
        public String onLessThan(String fieldName, Object upperBound, boolean inclusive) {
            var cf = requireColumnField(fieldName, "lessThan");
            var val = cf.normalize(convertValue(cf.valueType(), upperBound));
            var op = inclusive ? " <= " : " < ";
            return TABLE_ALIAS + "." + cf.columnName() + op + bindings.add(val);
        }

        @Override
        public String onGreaterThan(String fieldName, Object lowerBound, boolean inclusive) {
            var cf = requireColumnField(fieldName, "greaterThan");
            var val = cf.normalize(convertValue(cf.valueType(), lowerBound));
            var op = inclusive ? " >= " : " > ";
            return TABLE_ALIAS + "." + cf.columnName() + op + bindings.add(val);
        }

        @Override
        public String onBetween(
                String fieldName, Object fromKey, boolean fromInclusive, Object toKey, boolean toInclusive) {
            var cf = requireColumnField(fieldName, "between");
            var from = cf.normalize(convertValue(cf.valueType(), fromKey));
            var to = cf.normalize(convertValue(cf.valueType(), toKey));
            var col = TABLE_ALIAS + "." + cf.columnName();
            var lowOp = fromInclusive ? " >= " : " > ";
            var highOp = toInclusive ? " <= " : " < ";
            return "(" + col + lowOp + bindings.add(from) + " AND " + col + highOp + bindings.add(to) + ")";
        }

        @Override
        public String onNotBetween(
                String fieldName, Object fromKey, boolean fromInclusive, Object toKey, boolean toInclusive) {
            var cf = requireColumnField(fieldName, "notBetween");
            var from = cf.normalize(convertValue(cf.valueType(), fromKey));
            var to = cf.normalize(convertValue(cf.valueType(), toKey));
            var col = TABLE_ALIAS + "." + cf.columnName();
            var lowOp = fromInclusive ? " < " : " <= ";
            var highOp = toInclusive ? " > " : " >= ";
            return "(" + col + lowOp + bindings.add(from) + " OR " + col + highOp + bindings.add(to) + ")";
        }

        @Override
        public String onIsNull(String fieldName) {
            return switch (resolveField(fields, fieldName)) {
                case FieldMapping.ColumnField cf -> {
                    Assert.isTrue(cf.nullable(), "Index " + fieldName + " is not nullable");
                    yield TABLE_ALIAS + "." + cf.columnName() + " IS NULL";
                }
                case FieldMapping.MultiValueTableField mv ->
                    "NOT EXISTS (SELECT 1 FROM " + mv.joinTable() + " mv WHERE mv." + mv.ownerColumn() + " = "
                            + OWNER_NAME_EXPR + ")";
                case FieldMapping.ComputedField computed ->
                    computed.predicateRenderer().render(TABLE_ALIAS, Queries.isNull(fieldName), bindings);
            };
        }

        @Override
        public String onIsNotNull(String fieldName) {
            return switch (resolveField(fields, fieldName)) {
                case FieldMapping.ColumnField cf -> {
                    Assert.isTrue(cf.nullable(), "Index is not nullable");
                    yield TABLE_ALIAS + "." + cf.columnName() + " IS NOT NULL";
                }
                case FieldMapping.MultiValueTableField mv ->
                    "EXISTS (SELECT 1 FROM " + mv.joinTable() + " mv WHERE mv." + mv.ownerColumn() + " = "
                            + OWNER_NAME_EXPR + ")";
                case FieldMapping.ComputedField computed ->
                    computed.predicateRenderer()
                            .render(TABLE_ALIAS, Queries.isNull(fieldName).not(), bindings);
            };
        }

        @Override
        public String onStringContains(String fieldName, String keyword) {
            var cf = requireStringColumnField(fieldName, "stringContains");
            var pattern = "%" + escapeLike(keyword.toLowerCase()) + "%";
            return "LOWER(" + TABLE_ALIAS + "." + cf.columnName() + ") LIKE " + bindings.add(pattern) + " ESCAPE '\\'";
        }

        @Override
        public String onStringNotContains(String fieldName, String keyword) {
            var cf = requireStringColumnField(fieldName, "stringNotContains");
            var pattern = "%" + escapeLike(keyword.toLowerCase()) + "%";
            return "LOWER(" + TABLE_ALIAS + "." + cf.columnName() + ") NOT LIKE " + bindings.add(pattern)
                    + " ESCAPE '\\'";
        }

        @Override
        public String onStringStartsWith(String fieldName, String prefix) {
            var cf = requireStringColumnField(fieldName, "stringStartsWith");
            var pattern = escapeLike(prefix) + "%";
            return TABLE_ALIAS + "." + cf.columnName() + " LIKE " + bindings.add(pattern) + " ESCAPE '\\'";
        }

        @Override
        public String onStringNotStartsWith(String fieldName, String prefix) {
            var cf = requireStringColumnField(fieldName, "stringNotStartsWith");
            var pattern = escapeLike(prefix) + "%";
            return TABLE_ALIAS + "." + cf.columnName() + " NOT LIKE " + bindings.add(pattern) + " ESCAPE '\\'";
        }

        @Override
        public String onStringEndsWith(String fieldName, String suffix) {
            var cf = requireStringColumnField(fieldName, "stringEndsWith");
            var pattern = "%" + escapeLike(suffix.toLowerCase());
            return "LOWER(" + TABLE_ALIAS + "." + cf.columnName() + ") LIKE " + bindings.add(pattern) + " ESCAPE '\\'";
        }

        @Override
        public String onStringNotEndsWith(String fieldName, String suffix) {
            var cf = requireStringColumnField(fieldName, "stringNotEndsWith");
            var pattern = "%" + escapeLike(suffix.toLowerCase());
            return "LOWER(" + TABLE_ALIAS + "." + cf.columnName() + ") NOT LIKE " + bindings.add(pattern)
                    + " ESCAPE '\\'";
        }

        @Override
        public String onAll(String fieldName) {
            return switch (resolveField(fields, fieldName)) {
                case FieldMapping.ColumnField cf ->
                    cf.nullable() ? TABLE_ALIAS + "." + cf.columnName() + " IS NOT NULL" : "1 = 1";
                case FieldMapping.MultiValueTableField ignored -> "1 = 1";
                case FieldMapping.ComputedField computed ->
                    computed.predicateRenderer().render(TABLE_ALIAS, Queries.all(fieldName), bindings);
            };
        }

        @Override
        public String onNone(String fieldName) {
            resolveField(fields, fieldName);
            return "1 = 0";
        }

        @Override
        public String onLabelExists(String labelKey) {
            return labelStorage.renderLabelExists(resourceType, OWNER_NAME_EXPR, labelKey, bindings);
        }

        @Override
        public String onLabelNotExists(String labelKey) {
            return labelStorage.renderLabelNotExists(resourceType, OWNER_NAME_EXPR, labelKey, bindings);
        }

        @Override
        public String onLabelEquals(String labelKey, String labelValue) {
            return labelStorage.renderLabelEquals(resourceType, OWNER_NAME_EXPR, labelKey, labelValue, bindings);
        }

        @Override
        public String onLabelNotEquals(String labelKey, String labelValue) {
            return labelStorage.renderLabelNotEquals(resourceType, OWNER_NAME_EXPR, labelKey, labelValue, bindings);
        }

        @Override
        public String onLabelIn(String labelKey, Collection<String> labelValues) {
            return labelStorage.renderLabelIn(resourceType, OWNER_NAME_EXPR, labelKey, labelValues, bindings);
        }

        @Override
        public String onLabelNotIn(String labelKey, Collection<String> labelValues) {
            return labelStorage.renderLabelNotIn(resourceType, OWNER_NAME_EXPR, labelKey, labelValues, bindings);
        }

        private FieldMapping.ColumnField requireColumnField(String fieldName, String operation) {
            var field = resolveField(fields, fieldName);
            if (!(field instanceof FieldMapping.ColumnField cf)) {
                throw new UnsupportedOperationException(
                        "Field " + fieldName + " does not support " + operation + " operation");
            }
            return cf;
        }

        private FieldMapping.ColumnField requireStringColumnField(String fieldName, String operation) {
            var cf = requireColumnField(fieldName, operation);
            Assert.isTrue(
                    cf.valueType().equals(String.class),
                    "Field " + fieldName + " must have String type for " + operation);
            return cf;
        }
    }
}
