package run.halo.app.localization;

import java.time.Duration;
import java.util.IllformedLocaleException;
import java.util.Locale;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.http.server.PathContainer;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;
import run.halo.app.infra.utils.PublicApiPaths;
import run.halo.app.plugin.extensionpoint.ExtensionGetter;
import run.halo.app.theme.ThemeLocaleContextResolver;

/**
 * Applies an explicitly requested {@code language} query parameter to public API reads and public index search.
 *
 * <p>Uses {@link ThemeLocaleContextResolver#LANGUAGE_PARAMETER_NAME} so public APIs and theme pages share one
 * consistent language query parameter. Console and user-center APIs are excluded by {@link PublicApiPaths}.
 *
 * @since 2.28.0
 */
@Component
@Order(Ordered.LOWEST_PRECEDENCE)
@RequiredArgsConstructor
public class PublicApiLocalizationWebFilter implements WebFilter {

    public static final String PUBLIC_SEARCH_PATH = "/apis/api.halo.run/v1alpha1/indices/-/search";

    private static final Duration RESOLVE_TIMEOUT = Duration.ofSeconds(2);

    private final ExtensionGetter extensionGetter;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        if (!isLocalizableRequest(exchange)) {
            return chain.filter(exchange);
        }
        var languageTag =
                exchange.getRequest().getQueryParams().getFirst(ThemeLocaleContextResolver.LANGUAGE_PARAMETER_NAME);
        if (languageTag == null || languageTag.isBlank()) {
            return chain.filter(exchange);
        }
        return Mono.deferContextual(view -> {
            if (view.hasKey(LocalizationContext.class)) {
                return chain.filter(exchange);
            }
            return resolve(languageTag)
                    .map(Optional::of)
                    .defaultIfEmpty(Optional.empty())
                    .flatMap(context -> context.map(value -> {
                                exchange.getAttributes().put(LocalizationContext.EXCHANGE_ATTRIBUTE, value);
                                return chain.filter(exchange)
                                        .contextWrite(current -> current.put(LocalizationContext.class, value));
                            })
                            .orElseGet(() -> chain.filter(exchange)));
        });
    }

    private Mono<LocalizationContext> resolve(String languageTag) {
        Locale requested;
        try {
            requested = new Locale.Builder().setLanguageTag(languageTag.trim()).build();
        } catch (IllformedLocaleException ignored) {
            return Mono.empty();
        }
        if (requested.getLanguage().isEmpty()) {
            return Mono.empty();
        }
        return extensionGetter
                .getEnabledExtension(ResourceLocalizationProvider.class)
                .flatMap(provider -> provider.resolveContext(requested, LocalizationScope.PUBLIC_API))
                .filter(context -> context.scope() == LocalizationScope.PUBLIC_API)
                .timeout(RESOLVE_TIMEOUT)
                .onErrorResume(error -> Mono.empty());
    }

    static boolean isLocalizableRequest(ServerWebExchange exchange) {
        var method = exchange.getRequest().getMethod();
        var path = exchange.getRequest().getPath().pathWithinApplication();
        if (method == HttpMethod.POST) {
            return PUBLIC_SEARCH_PATH.equals(path.value());
        }
        if (method != HttpMethod.GET && method != HttpMethod.HEAD) {
            return false;
        }
        return isPublicApiPath(path);
    }

    private static boolean isPublicApiPath(PathContainer path) {
        return PublicApiPaths.matches(path);
    }
}
