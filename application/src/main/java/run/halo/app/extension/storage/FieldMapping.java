package run.halo.app.extension.storage;

import java.util.function.Function;
import java.util.function.UnaryOperator;
import org.jspecify.annotations.Nullable;
import run.halo.app.extension.index.query.Condition;

/**
 * Declarative mapping from an Extension query field name (e.g. {@code spec.username}, {@code subjects}) to its
 * relational SQL representation.
 */
public sealed interface FieldMapping {

    /** The query field name used in {@code FieldSelector}, {@code Queries}, and {@code Sort}. */
    String fieldName();

    /** Single-value column directly stored on the entity's main table. */
    record ColumnField(
            String fieldName,
            String columnName,
            Class<?> valueType,
            boolean nullable,
            @Nullable UnaryOperator<Object> normalizer)
            implements FieldMapping {

        public ColumnField(String fieldName, String columnName, Class<?> valueType, boolean nullable) {
            this(fieldName, columnName, valueType, nullable, null);
        }

        public Object normalize(Object value) {
            return normalizer == null ? value : normalizer.apply(value);
        }
    }

    /**
     * Multi-value field stored in a normalized child/join table (e.g. {@code role_binding_subjects},
     * {@code post_tags}). Queries are translated to {@code EXISTS} / {@code NOT EXISTS} subqueries.
     */
    record MultiValueTableField(
            String fieldName,
            String joinTable,
            String ownerColumn,
            String valueColumn,
            Class<?> valueType,
            @Nullable UnaryOperator<Object> normalizer)
            implements FieldMapping {

        public MultiValueTableField(
                String fieldName, String joinTable, String ownerColumn, String valueColumn, Class<?> valueType) {
            this(fieldName, joinTable, ownerColumn, valueColumn, valueType, null);
        }

        public Object normalize(Object value) {
            return normalizer == null ? value : normalizer.apply(value);
        }
    }

    /**
     * Derived SQL predicate/sort mapping (e.g. {@code requireSyncOnStartup} computed from {@code observed_version <
     * version}).
     */
    record ComputedField(
            String fieldName,
            PredicateRenderer predicateRenderer,
            @Nullable Function<Boolean, String> sortRenderer) implements FieldMapping {

        @FunctionalInterface
        public interface PredicateRenderer {
            String render(String tableAlias, Condition condition, SqlBindings bindings);
        }
    }
}
