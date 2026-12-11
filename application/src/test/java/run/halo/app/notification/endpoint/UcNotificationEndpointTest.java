package run.halo.app.notification.endpoint;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;
import run.halo.app.extension.ListResult;
import run.halo.app.extension.PageRequest;
import run.halo.app.notification.UserNotificationService;
import run.halo.app.notification.UserNotificationStats;
import run.halo.app.notification.store.NotificationRecord;

/** Tests for {@link UcNotificationEndpoint}. */
@ExtendWith(MockitoExtension.class)
class UcNotificationEndpointTest {

    @Mock
    UserNotificationService notificationService;

    WebTestClient webTestClient;

    @BeforeEach
    void setUp() {
        var endpoint = new UcNotificationEndpoint(notificationService);
        var auth = new UsernamePasswordAuthenticationToken(
                "alice", "N/A", AuthorityUtils.createAuthorityList("ROLE_AUTHENTICATED"));
        webTestClient = WebTestClient.bindToRouterFunction(endpoint.endpoint())
                .webFilter((exchange, chain) ->
                        chain.filter(exchange).contextWrite(ReactiveSecurityContextHolder.withAuthentication(auth)))
                .build();
    }

    @Test
    void listsCurrentUserNotifications() {
        var now = Instant.parse("2026-12-08T08:00:00Z");
        var rec = NotificationRecord.builder()
                .name("n1")
                .recipient("alice")
                .reasonType("new-comment-on-post")
                .title("New comment")
                .rawContent("raw")
                .htmlContent("<p>html</p>")
                .unread(true)
                .createdAt(now)
                .build();
        when(notificationService.listByUser(eq("alice"), eq(true), isNull(), any()))
                .thenReturn(Mono.just(new ListResult<>(1, 20, 1L, List.of(rec))));

        webTestClient
                .get()
                .uri("/notifications?unread=true&page=1&size=20")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.total")
                .isEqualTo(1)
                .jsonPath("$.items[0].name")
                .isEqualTo("n1")
                .jsonPath("$.items[0].reasonType")
                .isEqualTo("new-comment-on-post")
                .jsonPath("$.items[0].unread")
                .isEqualTo(true);
    }

    @Test
    void getsNotificationStats() {
        when(notificationService.getStatsByUser("alice")).thenReturn(Mono.just(new UserNotificationStats(3, 7)));

        webTestClient
                .get()
                .uri("/notifications/-/stats")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.unread")
                .isEqualTo(3)
                .jsonPath("$.read")
                .isEqualTo(7);
    }

    @Test
    void countsUnreadNotifications() {
        when(notificationService.countUnreadByUser("alice")).thenReturn(Mono.just(7L));

        webTestClient
                .get()
                .uri("/notifications/-/unread-count")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.unreadCount")
                .isEqualTo(7);
    }

    @Test
    void marksAllAndSpecifiedNotificationsAsRead() {
        when(notificationService.markAllAsRead("alice")).thenReturn(Mono.just(12L));
        when(notificationService.markSpecifiedAsRead("alice", List.of("n1", "n2")))
                .thenReturn(Mono.just(2L));

        webTestClient
                .put()
                .uri("/notifications/-/read-all")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.updatedCount")
                .isEqualTo(12);

        webTestClient
                .put()
                .uri("/notifications/-/read")
                .bodyValue(new UcNotificationEndpoint.MarkReadRequest(List.of("n1", "n2")))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.updatedCount")
                .isEqualTo(2);
    }

    @Test
    void deletesNotificationsWithOptionalUnreadFilter() {
        when(notificationService.deleteAllByUser("alice", false)).thenReturn(Mono.just(3L));

        webTestClient
                .delete()
                .uri("/notifications?unread=false")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.deletedCount")
                .isEqualTo(3);
    }

    @Test
    void rejectsUnauthenticatedRequests() {
        var endpoint = new UcNotificationEndpoint(notificationService);
        var unauthClient =
                WebTestClient.bindToRouterFunction(endpoint.endpoint()).build();

        unauthClient.get().uri("/notifications").exchange().expectStatus().isForbidden();

        assertThat(endpoint.groupVersion().toString()).isEqualTo("uc.api.notification.halo.run/v1beta1");
    }

    @Test
    void usesDefaultPaginationWhenPageAndSizeOmitted() {
        var pageCaptor = ArgumentCaptor.forClass(PageRequest.class);
        when(notificationService.listByUser(eq("alice"), isNull(), isNull(), pageCaptor.capture()))
                .thenReturn(Mono.just(new ListResult<>(1, 20, 0L, List.of())));

        webTestClient.get().uri("/notifications").exchange().expectStatus().isOk();

        assertThat(pageCaptor.getValue().getPageNumber()).isEqualTo(UcNotificationEndpoint.DEFAULT_PAGE);
        assertThat(pageCaptor.getValue().getPageSize()).isEqualTo(UcNotificationEndpoint.DEFAULT_PAGE_SIZE);
    }

    @Test
    void rejectsInvalidQueryParametersAndInvalidBatchPayloads() {
        webTestClient
                .get()
                .uri("/notifications?unread=invalid")
                .exchange()
                .expectStatus()
                .isBadRequest();

        webTestClient
                .delete()
                .uri("/notifications?unread=invalid")
                .exchange()
                .expectStatus()
                .isBadRequest();

        webTestClient
                .get()
                .uri("/notifications?page=99999999999999999999")
                .exchange()
                .expectStatus()
                .isBadRequest();

        webTestClient
                .get()
                .uri("/notifications?page=0")
                .exchange()
                .expectStatus()
                .isBadRequest();

        webTestClient
                .get()
                .uri("/notifications?size=-5")
                .exchange()
                .expectStatus()
                .isBadRequest();

        webTestClient
                .put()
                .uri("/notifications/-/read")
                .contentType(MediaType.APPLICATION_JSON)
                .exchange()
                .expectStatus()
                .isBadRequest();

        var tooManyNames = IntStream.range(0, UcNotificationEndpoint.MAX_BATCH_NAMES + 1)
                .mapToObj(i -> "n-" + i)
                .toList();
        webTestClient
                .put()
                .uri("/notifications/-/read")
                .bodyValue(new UcNotificationEndpoint.MarkReadRequest(tooManyNames))
                .exchange()
                .expectStatus()
                .isBadRequest();
    }
}
