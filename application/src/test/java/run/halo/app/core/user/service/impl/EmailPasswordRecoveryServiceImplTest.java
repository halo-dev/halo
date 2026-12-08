package run.halo.app.core.user.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.util.ArrayList;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import run.halo.app.core.extension.User;
import run.halo.app.core.user.service.InMemoryResetTokenRepository;
import run.halo.app.core.user.service.InvalidResetTokenException;
import run.halo.app.core.user.service.UserService;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.ReactiveExtensionClient;
import run.halo.app.infra.ExternalLinkProcessor;
import run.halo.app.notification.NotificationCenter;
import run.halo.app.notification.NotificationRequest;
import run.halo.app.notification.UserIdentity;

/**
 * Tests for {@link EmailPasswordRecoveryServiceImpl}.
 *
 * @author guqing
 * @since 2.11.0
 */
@ExtendWith(MockitoExtension.class)
class EmailPasswordRecoveryServiceImplTest {

    @Test
    @SuppressWarnings("unchecked")
    void sendsTransactionalDirectNotificationAndInvalidatesUsedTokenOnly() {
        var linkProcessor = mock(ExternalLinkProcessor.class);
        var client = mock(ReactiveExtensionClient.class);
        var center = mock(NotificationCenter.class);
        var userService = mock(UserService.class);
        var tokens = new InMemoryResetTokenRepository();
        var service = new EmailPasswordRecoveryServiceImpl(linkProcessor, client, center, userService, tokens);

        var user = new User();
        user.setMetadata(new Metadata());
        user.getMetadata().setName("alice");
        user.getSpec().setEmail("alice@example.com");
        user.getSpec().setEmailVerified(true);
        when(client.fetch(User.class, "alice")).thenReturn(Mono.just(user));
        when(linkProcessor.processLink(any(URI.class)))
                .thenAnswer(invocation -> Mono.just(invocation.getArgument(0, URI.class)));

        var requests = new ArrayList<NotificationRequest>();
        when(center.send(any(Consumer.class))).thenAnswer(invocation -> {
            Consumer<NotificationRequest.Builder> consumer = invocation.getArgument(0);
            var builder = NotificationRequest.builder();
            consumer.accept(builder);
            requests.add(builder.build());
            return Mono.empty();
        });

        service.sendPasswordResetEmail("alice", "alice@example.com").block();
        service.sendPasswordResetEmail("alice", "alice@example.com").block();
        assertThat(requests).hasSize(2);
        assertThat(requests.getFirst().reasonType()).isEqualTo("reset-password-by-email");
        assertThat(requests.getFirst().transactional()).isTrue();
        assertThat(requests.getFirst().recipients())
                .containsExactly(UserIdentity.anonymousWithEmail("alice@example.com"));

        var oldToken = token(requests.getFirst());
        var newToken = token(requests.getLast());
        when(userService.updateWithRawPassword("alice", "new-password")).thenReturn(Mono.just(user));

        service.changePassword("new-password", oldToken)
                .as(StepVerifier::create)
                .verifyComplete();

        service.getValidResetToken(oldToken)
                .as(StepVerifier::create)
                .expectError(InvalidResetTokenException.class)
                .verify();
        service.getValidResetToken(newToken)
                .as(StepVerifier::create)
                .assertNext(resetToken -> assertThat(resetToken.username()).isEqualTo("alice"))
                .verifyComplete();
    }

    private String token(NotificationRequest request) {
        var path = URI.create(request.attributes().get("link").toString()).getPath();
        return path.substring(path.lastIndexOf('/') + 1);
    }
}
