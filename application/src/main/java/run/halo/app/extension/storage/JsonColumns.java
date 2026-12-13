package run.halo.app.extension.storage;

import org.jspecify.annotations.Nullable;
import org.springframework.util.StringUtils;
import run.halo.app.infra.utils.JacksonUtils;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/** JSON text columns for extension fields that are stored whole and are not queried as indexes. */
public final class JsonColumns {

    private static final JsonMapper JSON_MAPPER = JacksonUtils.MAPPER;

    private JsonColumns() {}

    public static @Nullable String write(@Nullable Object value) {
        return value == null ? null : JSON_MAPPER.writeValueAsString(value);
    }

    public static <T> @Nullable T read(@Nullable String json, TypeReference<T> type) {
        if (!StringUtils.hasText(json)) {
            return null;
        }
        return JSON_MAPPER.readValue(json, type);
    }
}
