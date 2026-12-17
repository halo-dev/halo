package run.halo.app.security.sudo;

import org.springframework.security.core.Authentication;
import org.springframework.security.web.server.WebFilterExchange;
import org.springframework.security.web.server.authentication.logout.ServerLogoutHandler;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
class SudoLogoutHandler implements ServerLogoutHandler {

    @Override
    public Mono<Void> logout(WebFilterExchange exchange, Authentication authentication) {
        return exchange.getExchange()
                .getSession()
                .doOnNext(session -> {
                    var attributes = session.getAttributes();
                    attributes.remove(SudoService.SESSION_ATTRIBUTE);
                    attributes.remove(SudoService.SESSION_USERNAME_ATTRIBUTE);
                })
                .then();
    }
}
