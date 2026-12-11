package run.halo.app.localization;

import java.util.List;
import java.util.Locale;
import java.util.function.Function;
import org.pf4j.ExtensionPoint;
import reactor.core.publisher.Mono;
import run.halo.app.extension.ConfigMap;
import run.halo.app.extension.Extension;
import run.halo.app.extension.Ref;

/**
 * Single public-presentation localization extension point implemented by a localization plugin.
 *
 * <p>This is a {@code SINGLETON} extension point. Core enforces the public request scope, batch boundaries, and
 * timeouts, then delegates display projection to the enabled provider. Implementations own field mapping, translation
 * storage lookup, source freshness checks, and isolated copy creation.
 *
 * <p>Implementations must remain non-blocking and read-only: never mutate the supplied source instances, persist
 * projected values, or trigger machine translation during a public read. Return the original source instance whenever
 * no display value changes.
 *
 * <pre>{@code
 * @Component
 * public class MyLocalizationProvider implements ResourceLocalizationProvider {
 *     @Override
 *     public <T extends Extension> Mono<List<T>> localizeExtensions(
 *             List<T> sources, LocalizationContext context) {
 *         return projectPublishedTranslations(sources, context);
 *     }
 * }
 * }</pre>
 *
 * @see ResourcePresentationService
 * @see LocalizationContext
 * @since 2.28.0
 */
public interface ResourceLocalizationProvider extends ExtensionPoint {

    /**
     * Resolves an explicitly requested language tag into a configured localization context for a public API request.
     *
     * <p>Providers validate enabled site languages and attach source and fallback locales. An empty result retains
     * source values. This method does not authorize the request or perform translation work.
     *
     * @param requested explicitly requested language
     * @param scope consumer scope; public API filters request {@link LocalizationScope#PUBLIC_API}
     * @return configured localization context, or an empty publisher when unavailable
     */
    default Mono<LocalizationContext> resolveContext(Locale requested, LocalizationScope scope) {
        return Mono.empty();
    }

    /**
     * Projects already-loaded Extension instances into isolated display copies while preserving order and cardinality.
     *
     * <p>Receiving the loaded source instances directly allows providers to inspect current source values without
     * re-fetching resources from storage. Never mutate input instances or change resource identities.
     *
     * @param <T> extension type
     * @param sources original, already authorized source extensions
     * @param context requested language, ordered fallbacks, and consumer scope
     * @return display extensions in source order with the same cardinality as {@code sources}
     */
    default <T extends Extension> Mono<List<T>> localizeExtensions(List<T> sources, LocalizationContext context) {
        return Mono.just(sources);
    }

    /**
     * Projects detached non-Extension display objects (such as custom R2DBC domain DTOs) into isolated display copies
     * while preserving order and cardinality.
     *
     * <p>Callers supply {@code refExtractor} to identify each object with a stable {@link Ref}. Never mutate input
     * instances or return managed persistence entities.
     *
     * @param <T> detached display object type
     * @param sources original, already authorized display objects
     * @param refExtractor pure function returning the stable {@link Ref} identity of each object
     * @param context requested language, ordered fallbacks, and consumer scope
     * @return display objects in source order with the same cardinality as {@code sources}
     */
    default <T> Mono<List<T>> localizeObjects(
            List<T> sources, Function<T, Ref> refExtractor, LocalizationContext context) {
        return Mono.just(sources);
    }

    /**
     * Projects display values inside a site, theme, or plugin settings {@link ConfigMap}.
     *
     * <p>The supplied {@link ConfigMap} must not be mutated in place. Preserve unselected values and metadata; return
     * the source instance unchanged when no setting value is localized.
     *
     * @param source original settings configuration
     * @param context public request language and consumer scope
     * @return isolated display configuration, or an empty publisher to retain {@code source}
     */
    default Mono<ConfigMap> localizeSettings(ConfigMap source, LocalizationContext context) {
        return Mono.just(source);
    }

    /**
     * Maps a site-owned public URL to the requested language.
     *
     * <p>Implementations must be pure and non-blocking. Rewrite only supported links belonging to this site, preserving
     * query parameters and fragments. External, administrative, and unsupported links must remain unchanged.
     *
     * @param url original public URL
     * @param context requested language and consumer scope
     * @return localized URL, the original URL when unchanged, or null to retain the original
     */
    default String localizeUrl(String url, LocalizationContext context) {
        return url;
    }
}
