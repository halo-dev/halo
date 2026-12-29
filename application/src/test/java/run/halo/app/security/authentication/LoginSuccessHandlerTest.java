package run.halo.app.security.authentication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import java.net.URI;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.server.WebFilterExchange;
import org.springframework.web.reactive.function.server.ServerResponse;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import run.halo.app.security.HaloServerRequestCache;
import run.halo.app.security.LoginHandlerEnhancer;
import run.halo.app.security.LoginParameterRequestCache;

class LoginSuccessHandlerTest {

    private static final String SAVED_REQUEST_ATTR = "SPRING_SECURITY_SAVED_REQUEST";

    private static final Authentication AUTHENTICATION =
            UsernamePasswordAuthenticationToken.authenticated("alice", "n/a", List.of());

    private static final LoginHandlerEnhancer LOGIN_HANDLER_ENHANCER = new LoginHandlerEnhancer() {
        @Override
        public Mono<Void> onLoginSuccess(ServerWebExchange exchange, Authentication authentication) {
            return Mono.empty();
        }

        @Override
        public Mono<Void> onLoginFailure(ServerWebExchange exchange, AuthenticationException exception) {
            return Mono.empty();
        }
    };

    @ParameterizedTest
    @ValueSource(
            strings = {
                "//attacker.example/path",
                "/\\attacker.example/path",
                "https://halo.example//attacker.example/path"
            })
    void shouldFallbackToDefaultLocationForUnsafeSavedRequest(String savedRequest) {
        var exchange = exchangeWithSavedRequest(savedRequest);

        handler()
                .onAuthenticationSuccess(new WebFilterExchange(exchange, ignored -> Mono.empty()), AUTHENTICATION)
                .block();

        assertThat(exchange.getResponse().getHeaders().getLocation()).isEqualTo(URI.create("/uc"));
    }

    @Test
    void shouldKeepSafeSavedRequest() {
        var exchange = exchangeWithSavedRequest("/console/posts?page=2#section");

        handler()
                .onAuthenticationSuccess(new WebFilterExchange(exchange, ignored -> Mono.empty()), AUTHENTICATION)
                .block();

        assertThat(exchange.getResponse().getHeaders().getLocation())
                .isEqualTo(URI.create("/console/posts?page=2#section"));
    }

    private LoginSuccessHandler handler() {
        return new LoginSuccessHandler(
                mock(ServerResponse.Context.class),
                LOGIN_HANDLER_ENHANCER,
                mock(LoginParameterRequestCache.class),
                new HaloServerRequestCache());
    }

    private MockServerWebExchange exchangeWithSavedRequest(String savedRequest) {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.post("/login"));
        var session = exchange.getSession().block();
        assertThat(session).isNotNull();
        session.getAttributes().put(SAVED_REQUEST_ATTR, savedRequest);
        return exchange;
    }
}
