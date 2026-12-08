package run.halo.app.notification.endpoint;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;
import run.halo.app.notification.NotificationUnsubscribeService;

/**
 * Tests for {@link SubscriptionRouter}.
 *
 * @author guqing
 * @since 2.10.0
 */
@ExtendWith(MockitoExtension.class)
class SubscriptionRouterTest {

    @Mock
    NotificationUnsubscribeService unsubscribeService;

    WebTestClient webTestClient;

    @BeforeEach
    void setUp() {
        var router = new SubscriptionRouter(unsubscribeService);
        webTestClient = WebTestClient.bindToRouterFunction(router.notificationSubscriptionRouter())
                .build();
    }

    @Test
    void v1beta1UnsubscribeWithValidTokenReturnsOk() {
        when(unsubscribeService.unsubscribeByToken("valid-token")).thenReturn(Mono.just(true));

        webTestClient
                .get()
                .uri("/apis/api.notification.halo.run/v1beta1/unsubscribe?token=valid-token")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(String.class)
                .isEqualTo("Unsubscribe successfully.");

        verify(unsubscribeService).unsubscribeByToken("valid-token");
    }

    @Test
    void v1beta1PostUnsubscribeWithValidTokenReturnsOk() {
        when(unsubscribeService.unsubscribeByToken("valid-token")).thenReturn(Mono.just(true));

        webTestClient
                .post()
                .uri("/apis/api.notification.halo.run/v1beta1/unsubscribe?token=valid-token")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(String.class)
                .isEqualTo("Unsubscribe successfully.");
    }

    @Test
    void v1beta1UnsubscribeWithInvalidTokenReturnsBadRequest() {
        when(unsubscribeService.unsubscribeByToken("bad-token")).thenReturn(Mono.just(false));

        webTestClient
                .get()
                .uri("/apis/api.notification.halo.run/v1beta1/unsubscribe?token=bad-token")
                .exchange()
                .expectStatus()
                .isBadRequest()
                .expectBody(String.class)
                .isEqualTo("Invalid unsubscribe token.");
    }

    @Test
    void legacyV1alpha1UnsubscribeReturnsOk() {
        webTestClient
                .get()
                .uri("/apis/api.notification.halo.run/v1alpha1/subscriptions/sub-1/unsubscribe?token=legacy")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(String.class)
                .isEqualTo("Unsubscribe successfully.");
    }
}
