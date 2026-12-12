package run.halo.app.extension.storage;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.r2dbc.core.DatabaseClient;

/** Parameterized named-binding accumulator for SQL queries executed through {@link DatabaseClient}. */
public final class SqlBindings {

    private final Map<String, BoundValue> values = new LinkedHashMap<>();

    private int counter = 0;

    /** Registers a non-null value and returns its placeholder (e.g. {@code :p0}). */
    public String add(Object value) {
        var name = nextName();
        values.put(name, new BoundValue(normalizeValue(value), value.getClass()));
        return ":" + name;
    }

    /** Registers a possibly null value with its explicit Java type and returns its placeholder. */
    public String addNullable(@Nullable Object value, Class<?> type) {
        var name = nextName();
        values.put(name, new BoundValue(value == null ? null : normalizeValue(value), normalizeType(type)));
        return ":" + name;
    }

    /**
     * Expands a non-empty collection into individual named placeholders ({@code :p0, :p1, ...}) for portable {@code IN}
     * clauses across H2, MySQL, MariaDB, and PostgreSQL R2DBC drivers.
     */
    public String addAll(Collection<?> collection) {
        var placeholders = new ArrayList<String>(collection.size());
        for (var item : collection) {
            placeholders.add(add(item));
        }
        return String.join(", ", placeholders);
    }

    /** Applies all collected parameters to the given {@link DatabaseClient.GenericExecuteSpec}. */
    public DatabaseClient.GenericExecuteSpec bindTo(DatabaseClient.GenericExecuteSpec spec) {
        var current = spec;
        for (var entry : values.entrySet()) {
            var bound = entry.getValue();
            if (bound.value() == null) {
                current = current.bindNull(entry.getKey(), bound.type());
            } else {
                current = current.bind(entry.getKey(), bound.value());
            }
        }
        return current;
    }

    public Map<String, Object> asMap() {
        var map = new LinkedHashMap<String, Object>(values.size());
        values.forEach((k, v) -> map.put(k, v.value()));
        return map;
    }

    private String nextName() {
        return "p" + (counter++);
    }

    private static Object normalizeValue(Object value) {
        if (value instanceof Enum<?> enumVal) {
            return enumVal.name();
        }
        return value;
    }

    private static Class<?> normalizeType(Class<?> type) {
        if (type.isEnum()) {
            return String.class;
        }
        return type;
    }

    private record BoundValue(@Nullable Object value, Class<?> type) {}
}
