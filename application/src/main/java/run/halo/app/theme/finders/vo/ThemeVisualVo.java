package run.halo.app.theme.finders.vo;

import java.util.List;
import lombok.Builder;
import lombok.Value;

/**
 * A resolved visual document for theme rendering.
 *
 * @since 2.28.0
 */
@Value
@Builder
public class ThemeVisualVo {

    String template;

    List<ThemeVisualSectionVo> sections;

    /**
     * Create an empty document for a template.
     *
     * @param template template name
     * @return empty document
     */
    public static ThemeVisualVo empty(String template) {
        return ThemeVisualVo.builder().template(template).sections(List.of()).build();
    }
}
