package run.halo.app.extension.storage;

import io.r2dbc.spi.Readable;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import org.jspecify.annotations.Nullable;

/**
 * Cross-dialect R2DBC row reading helpers that normalize driver-specific column types (H2, MySQL, MariaDB, PostgreSQL).
 */
public final class RowReadUtils {

    private RowReadUtils() {}

    public static @Nullable String readString(Readable row, String column) {
        return row.get(column, String.class);
    }

    public static @Nullable Long readLong(Readable row, String column) {
        var value = row.get(column, Object.class);
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.longValue();
        }
        return Long.valueOf(value.toString());
    }

    public static @Nullable Integer readInteger(Readable row, String column) {
        var value = row.get(column, Object.class);
        if (value == null) {
            return null;
        }
        if (value instanceof Number number) {
            return number.intValue();
        }
        return Integer.valueOf(value.toString());
    }

    public static @Nullable Boolean readBoolean(Readable row, String column) {
        var value = row.get(column, Object.class);
        if (value == null) {
            return null;
        }
        if (value instanceof Boolean bool) {
            return bool;
        }
        if (value instanceof Number number) {
            return number.intValue() != 0;
        }
        return Boolean.valueOf(value.toString());
    }

    public static @Nullable Instant readInstant(Readable row, String column) {
        try {
            return row.get(column, Instant.class);
        } catch (IllegalArgumentException | UnsupportedOperationException ignored) {
            var value = row.get(column, Object.class);
            if (value == null) {
                return null;
            }
            return switch (value) {
                case Instant instant -> instant;
                case OffsetDateTime offsetDateTime -> offsetDateTime.toInstant();
                case ZonedDateTime zonedDateTime -> zonedDateTime.toInstant();
                case LocalDateTime localDateTime -> localDateTime.toInstant(ZoneOffset.UTC);
                default -> Instant.parse(value.toString());
            };
        }
    }
}
