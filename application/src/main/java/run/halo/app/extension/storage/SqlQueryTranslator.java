package run.halo.app.extension.storage;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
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
        var handler = new SqlConditionHandler(fields, mapping.multiValueFields(), resourceType, bindings);
        return ConditionDispatcher.dispatch(condition, handler);
    }

    private @Nullable String translateSort(RelationalEntityMapping<?> mapping, @Nullable Sort sort) {
        var fields = mapping.allFieldMappings();
        var clauses = new ArrayList<String>();
        boolean includesNameSort = false;
        if (sort != null && sort.isSorted()) {
            for (var order : sort) {
                var property = order.getProperty();
                boolean desc = order.isDescending();
                String dir = desc ? "DESC" : "ASC";
                if ("metadata.name".equals(property)) {
                    includesNameSort = true;
                }
                var colExpr = sortValueExpr(mapping, fields, property);
                if (sortNullable(mapping, fields, property)) {
                    // Align with DefaultIndexEngine.compareSortKeys (NULLS FIRST for ASC, NULLS LAST for DESC)
                    // using ANSI CASE expression for identical behavior across H2, MySQL, MariaDB, PostgreSQL.
                    clauses.add("(CASE WHEN " + colExpr + " IS NULL THEN 0 ELSE 1 END) " + dir);
                }
                clauses.add(colExpr + " " + dir);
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

    private String sortValueExpr(
            RelationalEntityMapping<?> mapping, Map<String, FieldMapping> fields, String property) {
        var multi = findMulti(mapping.multiValueFields(), property);
        if (multi != null) {
            // MultiValueIndex sorts by the minimum key. No rows means a null sort key.
            return "(SELECT MIN(mv." + multi.valueColumn() + ") FROM " + multi.tableName() + " mv WHERE mv."
                    + multi.ownerColumn() + " = " + OWNER_NAME_EXPR + ")";
        }
        return columnExpr(resolveField(fields, property));
    }

    private boolean sortNullable(
            RelationalEntityMapping<?> mapping, Map<String, FieldMapping> fields, String property) {
        if (findMulti(mapping.multiValueFields(), property) != null) {
            return true;
        }
        return resolveField(fields, property).nullable();
    }

    private static String rawColumnExpr(FieldMapping field) {
        return TABLE_ALIAS + "." + field.columnName();
    }

    private static String columnExpr(FieldMapping field) {
        var raw = rawColumnExpr(field);
        if (field.falseIfNull()) {
            return "(CASE WHEN " + raw + " IS NULL THEN FALSE ELSE " + raw + " END)";
        }
        if (field.lowercaseStoredKey()) {
            return "LOWER(" + raw + ")";
        }
        return raw;
    }

    private static String lowerColumnExpr(FieldMapping field) {
        return field.lowercaseStoredKey() ? columnExpr(field) : "LOWER(" + columnExpr(field) + ")";
    }

    private static RelationalEntityMapping.@Nullable MultiValueField findMulti(
            List<RelationalEntityMapping.MultiValueField> fields, String fieldName) {
        for (var field : fields) {
            if (field.fieldName().equals(fieldName)) {
                return field;
            }
        }
        return null;
    }

    private static String exists(RelationalEntityMapping.MultiValueField field, String predicate) {
        return "EXISTS (SELECT 1 FROM " + field.tableName() + " mv WHERE mv." + field.ownerColumn() + " = "
                + OWNER_NAME_EXPR + " AND " + predicate + ")";
    }

    private static String existsAny(RelationalEntityMapping.MultiValueField field) {
        return "EXISTS (SELECT 1 FROM " + field.tableName() + " mv WHERE mv." + field.ownerColumn() + " = "
                + OWNER_NAME_EXPR + ")";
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

        private final List<RelationalEntityMapping.MultiValueField> multiFields;

        private final String resourceType;

        private final SqlBindings bindings;

        SqlConditionHandler(
                Map<String, FieldMapping> fields,
                List<RelationalEntityMapping.MultiValueField> multiFields,
                String resourceType,
                SqlBindings bindings) {
            this.fields = fields;
            this.multiFields = multiFields;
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
            var multi = findMulti(multiFields, fieldName);
            if (multi != null) {
                var val = convertValue(multi.valueType(), key);
                return exists(multi, "mv." + multi.valueColumn() + " = " + bindings.add(val));
            }
            var field = resolveField(fields, fieldName);
            var val = field.normalize(convertValue(field.valueType(), key));
            return columnExpr(field) + " = " + bindings.add(val);
        }

        @Override
        public String onNotEqual(String fieldName, Object key) {
            var multi = findMulti(multiFields, fieldName);
            if (multi != null) {
                // MultiValueIndex.notEqual is notIn(singleton): a row must have some value, and none equal the key.
                var val = convertValue(multi.valueType(), key);
                return "(" + existsAny(multi) + " AND NOT "
                        + exists(multi, "mv." + multi.valueColumn() + " = " + bindings.add(val)) + ")";
            }
            var field = resolveField(fields, fieldName);
            var val = field.normalize(convertValue(field.valueType(), key));
            // SQL `col <> :v` naturally excludes NULL rows, matching SingleValueIndex.notEqual.
            return columnExpr(field) + " <> " + bindings.add(val);
        }

        @Override
        public String onIn(String fieldName, Collection<Object> keys) {
            var multi = findMulti(multiFields, fieldName);
            if (CollectionUtils.isEmpty(keys)) {
                if (multi == null) {
                    resolveField(fields, fieldName);
                }
                return "1 = 0";
            }
            if (multi != null) {
                var converted = convertMulti(multi, keys);
                return exists(multi, "mv." + multi.valueColumn() + " IN (" + bindings.addAll(converted) + ")");
            }
            var field = resolveField(fields, fieldName);
            var converted = keys.stream()
                    .map(k -> field.normalize(convertValue(field.valueType(), k)))
                    .distinct()
                    .collect(Collectors.toList());
            return columnExpr(field) + " IN (" + bindings.addAll(converted) + ")";
        }

        @Override
        public String onNotIn(String fieldName, Collection<Object> keys) {
            var multi = findMulti(multiFields, fieldName);
            if (CollectionUtils.isEmpty(keys)) {
                if (multi == null) {
                    resolveField(fields, fieldName);
                    return "1 = 0";
                }
                // MultiValueIndex.notIn(empty) is every indexed row.
                return "1 = 1";
            }
            if (multi != null) {
                var converted = convertMulti(multi, keys);
                return "(" + existsAny(multi) + " AND NOT "
                        + exists(multi, "mv." + multi.valueColumn() + " IN (" + bindings.addAll(converted) + ")")
                        + ")";
            }
            var field = resolveField(fields, fieldName);
            var converted = keys.stream()
                    .map(k -> field.normalize(convertValue(field.valueType(), k)))
                    .distinct()
                    .collect(Collectors.toList());
            return columnExpr(field) + " NOT IN (" + bindings.addAll(converted) + ")";
        }

        @Override
        public String onLessThan(String fieldName, Object upperBound, boolean inclusive) {
            rejectMulti(fieldName, "lessThan");
            var field = resolveField(fields, fieldName);
            var val = field.normalize(convertValue(field.valueType(), upperBound));
            var op = inclusive ? " <= " : " < ";
            return columnExpr(field) + op + bindings.add(val);
        }

        @Override
        public String onGreaterThan(String fieldName, Object lowerBound, boolean inclusive) {
            rejectMulti(fieldName, "greaterThan");
            var field = resolveField(fields, fieldName);
            var val = field.normalize(convertValue(field.valueType(), lowerBound));
            var op = inclusive ? " >= " : " > ";
            return columnExpr(field) + op + bindings.add(val);
        }

        @Override
        public String onBetween(
                String fieldName, Object fromKey, boolean fromInclusive, Object toKey, boolean toInclusive) {
            rejectMulti(fieldName, "between");
            var field = resolveField(fields, fieldName);
            var from = field.normalize(convertValue(field.valueType(), fromKey));
            var to = field.normalize(convertValue(field.valueType(), toKey));
            var col = columnExpr(field);
            var lowOp = fromInclusive ? " >= " : " > ";
            var highOp = toInclusive ? " <= " : " < ";
            return "(" + col + lowOp + bindings.add(from) + " AND " + col + highOp + bindings.add(to) + ")";
        }

        @Override
        public String onNotBetween(
                String fieldName, Object fromKey, boolean fromInclusive, Object toKey, boolean toInclusive) {
            rejectMulti(fieldName, "notBetween");
            var field = resolveField(fields, fieldName);
            var from = field.normalize(convertValue(field.valueType(), fromKey));
            var to = field.normalize(convertValue(field.valueType(), toKey));
            var col = columnExpr(field);
            var lowOp = fromInclusive ? " < " : " <= ";
            var highOp = toInclusive ? " > " : " >= ";
            return "(" + col + lowOp + bindings.add(from) + " OR " + col + highOp + bindings.add(to) + ")";
        }

        @Override
        public String onIsNull(String fieldName) {
            var multi = findMulti(multiFields, fieldName);
            if (multi != null) {
                return "NOT " + existsAny(multi);
            }
            var field = resolveField(fields, fieldName);
            Assert.isTrue(field.nullable(), "Index " + fieldName + " is not nullable");
            return rawColumnExpr(field) + " IS NULL";
        }

        @Override
        public String onIsNotNull(String fieldName) {
            var multi = findMulti(multiFields, fieldName);
            if (multi != null) {
                return existsAny(multi);
            }
            var field = resolveField(fields, fieldName);
            Assert.isTrue(field.nullable(), "Index is not nullable");
            return rawColumnExpr(field) + " IS NOT NULL";
        }

        @Override
        public String onStringContains(String fieldName, String keyword) {
            rejectMulti(fieldName, "stringContains");
            var cf = requireStringField(fieldName, "stringContains");
            var pattern = "%" + escapeLike(keyword.toLowerCase()) + "%";
            return lowerColumnExpr(cf) + " LIKE " + bindings.add(pattern) + " ESCAPE '\\'";
        }

        @Override
        public String onStringNotContains(String fieldName, String keyword) {
            rejectMulti(fieldName, "stringNotContains");
            var cf = requireStringField(fieldName, "stringNotContains");
            var pattern = "%" + escapeLike(keyword.toLowerCase()) + "%";
            return lowerColumnExpr(cf) + " NOT LIKE " + bindings.add(pattern) + " ESCAPE '\\'";
        }

        @Override
        public String onStringStartsWith(String fieldName, String prefix) {
            rejectMulti(fieldName, "stringStartsWith");
            var cf = requireStringField(fieldName, "stringStartsWith");
            var pattern = escapeLike(prefix) + "%";
            return columnExpr(cf) + " LIKE " + bindings.add(pattern) + " ESCAPE '\\'";
        }

        @Override
        public String onStringNotStartsWith(String fieldName, String prefix) {
            rejectMulti(fieldName, "stringNotStartsWith");
            var cf = requireStringField(fieldName, "stringNotStartsWith");
            var pattern = escapeLike(prefix) + "%";
            return columnExpr(cf) + " NOT LIKE " + bindings.add(pattern) + " ESCAPE '\\'";
        }

        @Override
        public String onStringEndsWith(String fieldName, String suffix) {
            rejectMulti(fieldName, "stringEndsWith");
            var cf = requireStringField(fieldName, "stringEndsWith");
            var pattern = "%" + escapeLike(suffix.toLowerCase());
            return lowerColumnExpr(cf) + " LIKE " + bindings.add(pattern) + " ESCAPE '\\'";
        }

        @Override
        public String onStringNotEndsWith(String fieldName, String suffix) {
            rejectMulti(fieldName, "stringNotEndsWith");
            var cf = requireStringField(fieldName, "stringNotEndsWith");
            var pattern = "%" + escapeLike(suffix.toLowerCase());
            return lowerColumnExpr(cf) + " NOT LIKE " + bindings.add(pattern) + " ESCAPE '\\'";
        }

        @Override
        public String onAll(String fieldName) {
            var multi = findMulti(multiFields, fieldName);
            if (multi != null) {
                // MultiValueIndex.all includes rows whose value set is empty.
                return "1 = 1";
            }
            var field = resolveField(fields, fieldName);
            return field.nullable() ? rawColumnExpr(field) + " IS NOT NULL" : "1 = 1";
        }

        @Override
        public String onNone(String fieldName) {
            if (findMulti(multiFields, fieldName) == null) {
                resolveField(fields, fieldName);
            }
            return "1 = 0";
        }

        private List<Object> convertMulti(RelationalEntityMapping.MultiValueField field, Collection<Object> keys) {
            return keys.stream()
                    .map(key -> convertValue(field.valueType(), key))
                    .distinct()
                    .collect(Collectors.toList());
        }

        private void rejectMulti(String fieldName, String operation) {
            if (findMulti(multiFields, fieldName) != null) {
                throw new UnsupportedOperationException(
                        "Multi-value index does not support " + operation + " operation");
            }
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

        private FieldMapping requireStringField(String fieldName, String operation) {
            var field = resolveField(fields, fieldName);
            Assert.isTrue(
                    field.valueType().equals(String.class),
                    "Field " + fieldName + " must have String type for " + operation);
            return field;
        }
    }
}
