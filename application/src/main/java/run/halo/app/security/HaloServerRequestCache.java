package run.halo.app.security;

import static org.springframework.security.web.server.util.matcher.ServerWebExchangeMatchers.pathMatchers;

import java.net.URI;
import java.util.Collections;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Pattern;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.server.RequestPath;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.security.web.server.savedrequest.WebSessionServerRequestCache;
import org.springframework.security.web.server.util.matcher.AndServerWebExchangeMatcher;
import org.springframework.security.web.server.util.matcher.MediaTypeServerWebExchangeMatcher;
import org.springframework.security.web.server.util.matcher.NegatedServerWebExchangeMatcher;
import org.springframework.security.web.server.util.matcher.ServerWebExchangeMatcher;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebSession;
import reactor.core.publisher.Mono;

/**
 * Halo server request cache implementation for saving redirect URI from query.
 *
 * @author johnniang
 */
public class HaloServerRequestCache extends WebSessionServerRequestCache {

    /**
     * Currently, we have no idea to customize the sessionAttributeName in WebSessionServerRequestCache, so we have to
     * copy the attr into here.
     */
    private static final String DEFAULT_SAVED_REQUEST_ATTR = "SPRING_SECURITY_SAVED_REQUEST";

    private static final String REDIRECT_URI_QUERY = "redirect_uri";

    private static final int MAX_DECODE_ROUNDS = 8;

    private static final Pattern SCHEME_PREFIX = Pattern.compile("^[A-Za-z][A-Za-z0-9+.\\-]*:");

    private final String sessionAttrName = DEFAULT_SAVED_REQUEST_ATTR;

    public HaloServerRequestCache() {
        super();
        setSaveRequestMatcher(createDefaultRequestMatcher());
    }

    @Override
    public Mono<Void> saveRequest(ServerWebExchange exchange) {
        var redirectUriQuery = exchange.getRequest().getQueryParams().getFirst(REDIRECT_URI_QUERY);
        if (StringUtils.isNotBlank(redirectUriQuery)) {
            var redirectUri = resolveRedirectUri(exchange.getRequest(), redirectUriQuery);
            if (redirectUri.isPresent()) {
                return saveRedirectUri(exchange, redirectUri.get());
            }
        }
        return super.saveRequest(exchange);
    }

    @Override
    public Mono<URI> getRedirectUri(ServerWebExchange exchange) {
        return super.getRedirectUri(exchange)
                .flatMap(uri -> Mono.justOrEmpty(resolveRedirectUri(exchange.getRequest(), uri.toString())));
    }

    @Override
    public Mono<ServerHttpRequest> removeMatchingRequest(ServerWebExchange exchange) {
        return getRedirectUri(exchange).flatMap(redirectUri -> {
            if (redirectUri.getFragment() != null) {
                var redirectUriInApplication = uriInApplication(exchange.getRequest(), redirectUri, false);
                var uriInApplication = uriInApplication(
                        exchange.getRequest(), exchange.getRequest().getURI());
                // compare the path and query only
                if (!Objects.equals(redirectUriInApplication, uriInApplication)) {
                    return Mono.empty();
                }
                // remove the exchange
                return exchange.getSession()
                        .map(WebSession::getAttributes)
                        .doOnNext(attributes -> attributes.remove(this.sessionAttrName))
                        .thenReturn(exchange.getRequest());
            }
            return super.removeMatchingRequest(exchange);
        });
    }

    private Mono<Void> saveRedirectUri(ServerWebExchange exchange, URI redirectUri) {
        return exchange.getSession()
                .map(WebSession::getAttributes)
                .doOnNext(attributes -> attributes.put(this.sessionAttrName, redirectUri.toString()))
                .then();
    }

    static Optional<URI> resolveRedirectUri(ServerHttpRequest request, @Nullable String redirectUri) {
        if (StringUtils.isBlank(redirectUri)) {
            return Optional.empty();
        }
        try {
            var normalized = uriInApplication(request, URI.create(redirectUri));
            return normalized == null ? Optional.empty() : Optional.of(URI.create(normalized));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    @Nullable
    public static String uriInApplication(ServerHttpRequest request, URI uri) {
        return uriInApplication(request, uri, true);
    }

    @Nullable
    public static String uriInApplication(ServerHttpRequest request, URI uri, boolean appendFragment) {
        if (!isSafeInputUri(request, uri)) {
            return null;
        }
        var rawPath = rawPath(uri);
        if (!isSafePath(rawPath)) {
            return null;
        }
        String pathWithinApplication;
        try {
            var contextPath = effectiveContextPath(request, rawPath);
            pathWithinApplication =
                    RequestPath.parse(uri, contextPath).pathWithinApplication().value();
        } catch (IllegalArgumentException e) {
            return null;
        }
        if (!isSafePath(pathWithinApplication)) {
            return null;
        }
        var query = uri.getRawQuery();
        var fragment = appendFragment ? uri.getRawFragment() : null;
        var target =
                pathWithinApplication + (query == null ? "" : "?" + query) + (fragment == null ? "" : "#" + fragment);
        if (target.isEmpty() || !isSafeRelativeTarget(target)) {
            return null;
        }
        return target;
    }

    private static boolean isSafeInputUri(ServerHttpRequest request, URI uri) {
        if (uri.getRawUserInfo() != null) {
            return false;
        }
        var scheme = uri.getScheme();
        if (scheme == null) {
            return uri.getRawAuthority() == null;
        }
        if (!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme)) {
            return false;
        }
        if (uri.isOpaque() || StringUtils.isBlank(uri.getRawAuthority()) || uri.getHost() == null) {
            return false;
        }
        var requestUri = request.getURI();
        var requestHost = requestUri.getHost();
        if (requestHost == null || !requestHost.equalsIgnoreCase(uri.getHost())) {
            return false;
        }
        return isCompatiblePort(requestUri.getScheme(), requestUri.getPort(), scheme, uri.getPort());
    }

    private static boolean isCompatiblePort(
            @Nullable String requestScheme, int requestPort, String uriScheme, int uriPort) {
        if (requestPort >= 0 && uriPort >= 0) {
            return requestPort == uriPort;
        }
        if (requestPort < 0 && uriPort < 0) {
            return true;
        }
        var explicitPort = requestPort >= 0 ? requestPort : uriPort;
        var scheme = requestPort >= 0 ? requestScheme : uriScheme;
        var defaultPort = "https".equalsIgnoreCase(scheme) ? 443 : 80;
        return explicitPort == defaultPort;
    }

    private static String effectiveContextPath(ServerHttpRequest request, String rawPath) {
        var contextPath = request.getPath().contextPath().value();
        if (StringUtils.isBlank(contextPath)) {
            return "";
        }
        if (rawPath.equals(contextPath)
                || (rawPath.startsWith(contextPath) && rawPath.charAt(contextPath.length()) == '/')) {
            return contextPath;
        }
        return "";
    }

    private static String rawPath(URI uri) {
        if (uri.getScheme() != null) {
            var path = uri.getRawPath();
            return path == null ? "" : path;
        }
        var schemeSpecificPart = uri.getRawSchemeSpecificPart();
        var queryIndex = schemeSpecificPart.indexOf('?');
        return queryIndex < 0 ? schemeSpecificPart : schemeSpecificPart.substring(0, queryIndex);
    }

    private static boolean isSafeRelativeTarget(String target) {
        try {
            var targetUri = URI.create(target);
            return !targetUri.isAbsolute()
                    && targetUri.getRawAuthority() == null
                    && targetUri.getRawUserInfo() == null
                    && targetUri.getRawPath() != null
                    && isSafePath(targetUri.getRawPath());
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static boolean isSafePath(String path) {
        var value = path;
        for (var i = 0; i < MAX_DECODE_ROUNDS; i++) {
            if (!isSafePathPrefix(value)) {
                return false;
            }
            var decoded = decodePercentEscapes(value);
            if (decoded.equals(value)) {
                return true;
            }
            value = decoded;
        }
        return isSafePathPrefix(value);
    }

    private static boolean isSafePathPrefix(String value) {
        var candidate = value.replace("\t", "").replace("\n", "").replace("\r", "");
        var start = 0;
        while (start < candidate.length() && candidate.charAt(start) <= 0x20) {
            start++;
        }
        candidate = candidate.substring(start);
        return !candidate.startsWith("//")
                && candidate.indexOf('\\') < 0
                && !SCHEME_PREFIX.matcher(candidate).find();
    }

    private static String decodePercentEscapes(String value) {
        var decoded = new StringBuilder(value.length());
        for (var i = 0; i < value.length(); i++) {
            var current = value.charAt(i);
            if (current == '%'
                    && i + 2 < value.length()
                    && isAsciiHexDigit(value.charAt(i + 1))
                    && isAsciiHexDigit(value.charAt(i + 2))) {
                decoded.append((char)
                        (Character.digit(value.charAt(i + 1), 16) * 16 + Character.digit(value.charAt(i + 2), 16)));
                i += 2;
            } else {
                decoded.append(current);
            }
        }
        return decoded.toString();
    }

    private static boolean isAsciiHexDigit(char c) {
        return (c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F');
    }

    private static ServerWebExchangeMatcher createDefaultRequestMatcher() {
        var get = pathMatchers(HttpMethod.GET, "/**");
        var notFavicon = new NegatedServerWebExchangeMatcher(pathMatchers(
                "/favicon.*",
                "/login/**",
                "/signup/**",
                "/password-reset/**",
                "/challenges/**",
                "/oauth2/**",
                "/social/**"));
        var html = new MediaTypeServerWebExchangeMatcher(MediaType.TEXT_HTML);
        html.setIgnoredMediaTypes(Collections.singleton(MediaType.ALL));
        return new AndServerWebExchangeMatcher(get, notFavicon, html);
    }
}
