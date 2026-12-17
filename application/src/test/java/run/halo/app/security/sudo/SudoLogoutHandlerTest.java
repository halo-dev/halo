package run.halo.app.security.sudo;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.web.server.WebFilterExchange;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class SudoLogoutHandlerTest {

    SudoLogoutHandler handler = new SudoLogoutHandler();

    @Test
    void shouldRemoveSudoSessionAttributesOnLogout() {
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.post("/logout"));
        var session = exchange.getSession().block();
        var attributes = session.getAttributes();
        attributes.put(SudoService.SESSION_ATTRIBUTE, Instant.now().toEpochMilli());
        attributes.put(SudoService.SESSION_USERNAME_ATTRIBUTE, "alice");

        var filterExchange = new WebFilterExchange(exchange, ignored -> Mono.empty());
        var authentication = UsernamePasswordAuthenticationToken.authenticated("alice", "n/a", null);

        StepVerifier.create(handler.logout(filterExchange, authentication)).verifyComplete();

        assertThat(attributes)
                .doesNotContainKeys(SudoService.SESSION_ATTRIBUTE, SudoService.SESSION_USERNAME_ATTRIBUTE);
    }
}
