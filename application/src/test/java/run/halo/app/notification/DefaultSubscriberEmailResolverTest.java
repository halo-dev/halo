package run.halo.app.notification;

import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import run.halo.app.core.extension.User;
import run.halo.app.extension.ReactiveExtensionClient;

/**
 * Tests for {@link DefaultSubscriberEmailResolver}.
 *
 * @author guqing
 * @since 2.10.0
 */
@ExtendWith(MockitoExtension.class)
class DefaultSubscriberEmailResolverTest {

    @Mock
    ReactiveExtensionClient client;

    @InjectMocks
    DefaultSubscriberEmailResolver resolver;

    @Test
    void resolvesAnonymousEmailDirectly() {
        var identity = UserIdentity.anonymousWithEmail("guest@example.com");
        StepVerifier.create(resolver.resolve(identity))
                .expectNext("guest@example.com")
                .verifyComplete();
    }

    @Test
    void resolvesVerifiedUserEmailOnly() {
        var verifiedUser = new User();
        verifiedUser.setSpec(new User.UserSpec());
        verifiedUser.getSpec().setEmail("alice@example.com");
        verifiedUser.getSpec().setEmailVerified(true);

        var unverifiedUser = new User();
        unverifiedUser.setSpec(new User.UserSpec());
        unverifiedUser.getSpec().setEmail("bob@example.com");
        unverifiedUser.getSpec().setEmailVerified(false);

        when(client.fetch(User.class, "alice")).thenReturn(Mono.just(verifiedUser));
        when(client.fetch(User.class, "bob")).thenReturn(Mono.just(unverifiedUser));

        StepVerifier.create(resolver.resolve(UserIdentity.of("alice")))
                .expectNext("alice@example.com")
                .verifyComplete();

        StepVerifier.create(resolver.resolve(UserIdentity.of("bob"))).verifyComplete();
    }
}
