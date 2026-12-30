package run.halo.app.theme.finders.vo;

import java.util.Map;
import lombok.Builder;
import lombok.Value;

/**
 * A repeatable block rendered by a theme.
 *
 * @since 2.28.0
 */
@Value
@Builder
public class ThemeVisualBlockVo {

    String id;

    String type;

    Map<String, Object> settings;
}
