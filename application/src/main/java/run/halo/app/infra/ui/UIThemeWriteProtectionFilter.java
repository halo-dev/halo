package run.halo.app.infra.ui;

import lombok.RequiredArgsConstructor;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import org.springframework.web.util.pattern.PathPattern;
import org.springframework.web.util.pattern.PathPatternParser;
import reactor.core.publisher.Mono;
import run.halo.app.core.extension.UITheme;
import run.halo.app.extension.ReactiveExtensionClient;

/** Prevents the extension API from modifying or deleting built-in UI themes. */
@Component
@Order(Ordered.LOWEST_PRECEDENCE)
@RequiredArgsConstructor
class UIThemeWriteProtectionFilter implements WebFilter {

    private static final PathPattern UI_THEME_PATH =
            PathPatternParser.defaultInstance.parse("/apis/ui.halo.run/v1alpha1/uithemes/{name}");

    private final ReactiveExtensionClient client;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        var method = exchange.getRequest().getMethod();
        if (method != HttpMethod.PUT && method != HttpMethod.PATCH && method != HttpMethod.DELETE) {
            return chain.filter(exchange);
        }
        var match =
                UI_THEME_PATH.matchAndExtract(exchange.getRequest().getPath().pathWithinApplication());
        if (match == null) {
            return chain.filter(exchange);
        }
        var name = match.getUriVariables().get("name");
        return client.fetch(UITheme.class, name)
                .flatMap(theme -> isBuiltin(theme) ? Mono.error(new UIThemeProtectedException(name)) : Mono.empty())
                .then(Mono.defer(() -> chain.filter(exchange)));
    }

    private static boolean isBuiltin(UITheme theme) {
        return theme.getMetadata() != null
                && theme.getMetadata().getLabels() != null
                && Boolean.parseBoolean(theme.getMetadata().getLabels().get(UITheme.BUILTIN_LABEL));
    }
}
