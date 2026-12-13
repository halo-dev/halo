package run.halo.app.extension.storage;

import java.util.function.UnaryOperator;
import org.jspecify.annotations.Nullable;

/**
 * Maps one Extension query field name (for example {@code spec.username}) onto a column of the entity table.
 *
 * <p>{@code lowercaseStoredKey} compares {@code LOWER(column)} with the raw query key. Use it when the in-memory index
 * stores a lowercased value but does not lowercase the query. {@code falseIfNull} treats SQL NULL as {@code false},
 * matching an index function that substitutes {@code false} for null before indexing.
 */
public record FieldMapping(
        String fieldName,
        String columnName,
        Class<?> valueType,
        boolean nullable,
        @Nullable UnaryOperator<Object> normalizer,
        boolean lowercaseStoredKey,
        boolean falseIfNull) {

    public FieldMapping(String fieldName, String columnName, Class<?> valueType, boolean nullable) {
        this(fieldName, columnName, valueType, nullable, null, false, false);
    }

    public FieldMapping(
            String fieldName,
            String columnName,
            Class<?> valueType,
            boolean nullable,
            @Nullable UnaryOperator<Object> normalizer) {
        this(fieldName, columnName, valueType, nullable, normalizer, false, false);
    }

    public Object normalize(Object value) {
        return normalizer == null ? value : normalizer.apply(value);
    }
}
