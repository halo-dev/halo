package run.halo.app.core.user.service.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static run.halo.app.core.user.service.impl.EmailVerificationServiceImpl.MAX_ATTEMPTS;

import java.util.ArrayList;
import java.util.function.Consumer;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import run.halo.app.core.user.service.impl.EmailVerificationServiceImpl.EmailVerificationManager.UsernameEmail;
import run.halo.app.extension.ReactiveExtensionClient;
import run.halo.app.infra.exception.EmailVerificationFailed;
import run.halo.app.notification.NotificationCenter;
import run.halo.app.notification.NotificationRequest;
import run.halo.app.notification.UserIdentity;

/**
 * Tests for {@link EmailVerificationServiceImpl}.
 *
 * @author guqing
 * @since 2.11.0
 */
@ExtendWith(MockitoExtension.class)
class EmailVerificationServiceImplTest {

    @Test
    @SuppressWarnings("unchecked")
    void sendsDirectTransactionalVerificationNotificationAndVerifiesLatestCode() {
        var client = mock(ReactiveExtensionClient.class);
        var center = mock(NotificationCenter.class);
        var service = new EmailVerificationServiceImpl(client, center);

        var requests = new ArrayList<NotificationRequest>();
        when(center.send(any(Consumer.class))).thenAnswer(invocation -> {
            Consumer<NotificationRequest.Builder> consumer = invocation.getArgument(0);
            var builder = NotificationRequest.builder();
            consumer.accept(builder);
            requests.add(builder.build());
            return Mono.empty();
        });

        StepVerifier.create(service.sendRegisterVerificationCode("test@example.com"))
                .verifyComplete();
        StepVerifier.create(service.sendRegisterVerificationCode("test@example.com"))
                .verifyComplete();

        assertThat(requests).hasSize(2);
        assertThat(requests.getLast().reasonType()).isEqualTo("email-verification");
        assertThat(requests.getLast().transactional()).isTrue();
        assertThat(requests.getLast().recipients())
                .containsExactly(UserIdentity.anonymousWithEmail("test@example.com"));

        var latestCode = (String) requests.getLast().attributes().get("code");
        service.verifyRegisterVerificationCode("test@example.com", latestCode)
                .as(StepVerifier::create)
                .expectNext(true)
                .verifyComplete();
        verifyNoInteractions(client);
    }

    @Nested
    class EmailVerificationManagerTest {

        @Test
        public void generateCodeTest() {
            var emailVerificationManager = new EmailVerificationServiceImpl.EmailVerificationManager();
            emailVerificationManager.generateCode("fake-user", "fake-email");
            var result = emailVerificationManager.contains("fake-user", "fake-email");
            assertThat(result).isTrue();

            emailVerificationManager.generateCode("guqing", "hi@halo.run");
            result = emailVerificationManager.contains("guqing", "hi@halo.run");
            assertThat(result).isTrue();

            result = emailVerificationManager.contains("123", "123");
            assertThat(result).isFalse();
        }

        @Test
        public void removeTest() {
            var emailVerificationManager = new EmailVerificationServiceImpl.EmailVerificationManager();
            emailVerificationManager.generateCode("fake-user", "fake-email");
            var result = emailVerificationManager.contains("fake-user", "fake-email");
            emailVerificationManager.removeCode("fake-user", "fake-email");
            result = emailVerificationManager.contains("fake-user", "fake-email");
            assertThat(result).isFalse();
        }

        @Test
        void verifyCodeTestNormal() {
            String username = "guqing";
            String email = "hi@halo.run";
            var emailVerificationManager = new EmailVerificationServiceImpl.EmailVerificationManager();
            var result = emailVerificationManager.verifyCode(username, email, "fake-code");
            assertThat(result).isFalse();

            var code = emailVerificationManager.generateCode(username, email);
            result = emailVerificationManager.verifyCode(username, email, "fake-code");
            assertThat(result).isFalse();

            result = emailVerificationManager.verifyCode(username, email, code);
            assertThat(result).isTrue();
        }

        @Test
        void verifyCodeFailedAfterMaxAttempts() {
            String username = "guqing";
            String email = "example@example.com";
            var emailVerificationManager = new EmailVerificationServiceImpl.EmailVerificationManager();
            var code = emailVerificationManager.generateCode(username, email);
            for (int i = 0; i <= MAX_ATTEMPTS; i++) {
                var result = emailVerificationManager.verifyCode(username, email, "fake-code");
                assertThat(result).isFalse();
            }

            assertThatThrownBy(() -> emailVerificationManager.verifyCode(username, email, code))
                    .isInstanceOf(EmailVerificationFailed.class)
                    .hasMessage("400 BAD_REQUEST \"Too many attempts. Please try again later.\"");
        }
    }

    @Test
    void shouldBeEqualUsernameEmailWithDifferentCase() {
        var expected = new UsernameEmail("faker", "a@b.com");
        var got = new UsernameEmail("faker", "A@B.com");
        assertEquals(expected, got);
    }
}
