package run.halo.app.notification.endpoint;

import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;
import run.halo.app.notification.UserNotificationService;
import run.halo.app.notification.UserNotificationStats;

@ExtendWith(MockitoExtension.class)
class UserNotificationEndpointTest {

    WebTestClient webClient;

    @Mock
    UserNotificationService notificationService;

    @InjectMocks
    UserNotificationEndpoint endpoint;

    @BeforeEach
    void setUp() {
        webClient = WebTestClient.bindToRouterFunction(endpoint.endpoint()).build();
    }

    @Test
    void shouldGetNotificationStats() {
        when(notificationService.getStatsByUser("faker")).thenReturn(Mono.just(new UserNotificationStats(3, 7)));

        webClient
                .get()
                .uri("/userspaces/faker/notifications/-/stats")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.unread")
                .isEqualTo(3)
                .jsonPath("$.read")
                .isEqualTo(7);
    }
}
