package run.halo.app.localization;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.cfg.JsonNodeFeature;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;

/**
 * Default JSON codec for detached localization DTOs.
 *
 * <p>Descriptors with custom serialization settings should override both codec methods instead of relying on this
 * helper.
 */
final class LocalizationJson {
    private static final ObjectMapper DEFAULT_MAPPER = JsonMapper.builder()
            .findAndAddModules()
            .configure(JsonNodeFeature.STRIP_TRAILING_BIGDECIMAL_ZEROES, false)
            .build();

    private LocalizationJson() {}

    static ObjectNode toJson(Object source) {
        return DEFAULT_MAPPER.valueToTree(source);
    }

    static <T> T fromJson(ObjectNode source, Class<T> resourceClass) {
        return DEFAULT_MAPPER.convertValue(source, resourceClass);
    }
}
