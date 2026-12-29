package run.halo.app.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.web.server.WebFilterExchange;
import reactor.core.publisher.Mono;

class HaloRedirectAuthenticationSuccessHandlerTest {

    private final HaloRedirectAuthenticationSuccessHandler handler =
            new HaloRedirectAuthenticationSuccessHandler("/console");

    private final UsernamePasswordAuthenticationToken authentication =
            UsernamePasswordAuthenticationToken.authenticated("alice", "n/a", List.of());

    @Test
    void shouldRedirectToDefaultLocationWhenRedirectUriIsAbsent() {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("https://halo.example/login/impersonate"));

        handler.onAuthenticationSuccess(new WebFilterExchange(exchange, ignored -> Mono.empty()), authentication)
                .block();

        assertThat(exchange.getResponse().getHeaders().getLocation()).isEqualTo(URI.create("/console"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/fake-success", "/console/posts?page=2#section"})
    void shouldRedirectToSafeRedirectUri(String redirectUri) {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("https://halo.example/login/impersonate")
                .queryParam("redirect_uri", redirectUri));

        handler.onAuthenticationSuccess(new WebFilterExchange(exchange, ignored -> Mono.empty()), authentication)
                .block();

        assertThat(exchange.getResponse().getHeaders().getLocation()).isEqualTo(URI.create(redirectUri));
    }

    @Test
    void shouldNormalizeSameSiteAbsoluteRedirectUri() {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("https://halo.example/login/impersonate")
                .queryParam("redirect_uri", "https://halo.example/console/posts?page=2#section"));

        handler.onAuthenticationSuccess(new WebFilterExchange(exchange, ignored -> Mono.empty()), authentication)
                .block();

        assertThat(exchange.getResponse().getHeaders().getLocation())
                .isEqualTo(URI.create("/console/posts?page=2#section"));
    }

    @Test
    void shouldKeepContextPathWhenRedirecting() {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/context/login/impersonate")
                .contextPath("/context")
                .queryParam("redirect_uri", "/context/fake-success?q=v#fragment"));

        handler.onAuthenticationSuccess(new WebFilterExchange(exchange, ignored -> Mono.empty()), authentication)
                .block();

        assertThat(exchange.getResponse().getHeaders().getLocation())
                .isEqualTo(URI.create("/context/fake-success?q=v#fragment"));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "https://halo.example//attacker.example/path",
                "https://halo.example///attacker.example/path",
                "https://halo.example/\\attacker.example/path",
                "//attacker.example",
                "//attacker.example/path",
                "///attacker.example/path",
                "////attacker.example/path",
                "/\\attacker.example/path",
                "\\/attacker.example/path",
                "\\\\attacker.example\\path",
                "/%5Cattacker.example/path",
                "/%252F%252Fattacker.example/path",
                "https://halo.example/%252F%252Fattacker.example/path",
                "%20%2F%2Fattacker.example/path",
                "%09%2F%2Fattacker.example/path",
                "https%3A%2F%2Fattacker.example/path",
                "https://attacker.example/console",
                "javascript:alert(1)",
                "https://halo.example"
            })
    void shouldFallbackToDefaultLocationForUnsafeRedirectUri(String redirectUri) {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("https://halo.example/login/impersonate")
                .queryParam("redirect_uri", redirectUri));

        handler.onAuthenticationSuccess(new WebFilterExchange(exchange, ignored -> Mono.empty()), authentication)
                .block();

        assertThat(exchange.getResponse().getHeaders().getLocation()).isEqualTo(URI.create("/console"));
    }
}
