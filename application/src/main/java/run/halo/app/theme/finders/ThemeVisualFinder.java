package run.halo.app.theme.finders;

import java.util.List;
import reactor.core.publisher.Mono;
import run.halo.app.theme.finders.vo.ThemeVisualSectionVo;
import run.halo.app.theme.finders.vo.ThemeVisualVo;

/**
 * A finder for the active theme's visual document.
 *
 * @since 2.28.0
 */
public interface ThemeVisualFinder {

    /**
     * Fetch the homepage visual document.
     *
     * @return visible sections with effective settings
     */
    Mono<ThemeVisualVo> get();

    /**
     * Fetch a visual document by template name.
     *
     * @param templateName template name, blank means the homepage template
     * @return visible sections with effective settings
     */
    Mono<ThemeVisualVo> get(String templateName);

    /**
     * Shortcut for {@code themeVisual.template}.
     *
     * @return resolved template name
     */
    Mono<String> getTemplate();

    /**
     * Shortcut for {@code themeVisual.sections}.
     *
     * @return visible sections with effective settings
     */
    Mono<List<ThemeVisualSectionVo>> getSections();
}
