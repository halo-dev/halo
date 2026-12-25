package run.halo.app.theme.finders.vo;

import java.util.List;
import java.util.Map;
import lombok.Builder;
import lombok.Value;
import org.jspecify.annotations.Nullable;

/**
 * A visible section rendered by a theme.
 *
 * @since 2.28.0
 */
@Value
@Builder
public class ThemeVisualSectionVo {

    String id;

    String type;

    @Nullable
    String variant;

    Map<String, Object> settings;

    List<ThemeVisualBlockVo> blocks;
}
