package run.halo.app.core.endpoint.console;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;
import run.halo.app.content.ContentUpdateParam;
import run.halo.app.content.ContentWrapper;
import run.halo.app.content.SinglePageQuery;
import run.halo.app.content.SinglePageRequest;
import run.halo.app.content.SinglePageService;
import run.halo.app.content.SinglePageStatusCounts;
import run.halo.app.content.TestPost;
import run.halo.app.core.extension.content.SinglePage;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.ReactiveExtensionClient;
import run.halo.app.extension.Ref;

/**
 * Tests for @{@link SinglePageEndpoint}.
 *
 * @author guqing
 * @since 2.3.0
 */
@ExtendWith(MockitoExtension.class)
class SinglePageEndpointTest {

    @Mock
    private ReactiveExtensionClient client;

    @Mock
    private SinglePageService singlePageService;

    @InjectMocks
    SinglePageEndpoint singlePageEndpoint;

    WebTestClient webTestClient;

    @BeforeEach
    void setUp() {
        webTestClient = WebTestClient.bindToRouterFunction(singlePageEndpoint.endpoint())
                .build();
    }

    @Test
    void updateSinglePage() {
        var page = singlePage("page-A");
        when(singlePageService.update(any())).thenReturn(Mono.just(page));

        webTestClient
                .put()
                .uri("/singlepages/page-A")
                .bodyValue(singlePageRequest(page))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(SinglePage.class)
                .value(updated -> assertThat(updated).isEqualTo(page));

        var requestCaptor = ArgumentCaptor.forClass(SinglePageRequest.class);
        verify(singlePageService).update(requestCaptor.capture());
        assertThat(requestCaptor.getValue().contentRequest().subjectRef().getName())
                .isEqualTo("page-A");
    }

    @Test
    void shouldRejectUpdateSinglePageWhenBodyNameDoesNotMatchPath() {
        var page = singlePage("page-B");

        webTestClient
                .put()
                .uri("/singlepages/page-A")
                .bodyValue(singlePageRequest(page))
                .exchange()
                .expectStatus()
                .isBadRequest();

        verifyNoInteractions(singlePageService);
    }

    @Test
    void shouldRejectUpdateSinglePageWhenBodyNameIsMissing() {
        var page = singlePage("page-A");
        page.getMetadata().setName(null);

        webTestClient
                .put()
                .uri("/singlepages/page-A")
                .bodyValue(singlePageRequest(page))
                .exchange()
                .expectStatus()
                .isBadRequest();

        verifyNoInteractions(singlePageService);
    }

    @Test
    void getSinglePageStatusCounts() {
        when(singlePageService.getStatusCounts(any(SinglePageQuery.class)))
                .thenReturn(Mono.just(new SinglePageStatusCounts(8, 5, 3)));

        webTestClient
                .get()
                .uri(uriBuilder -> uriBuilder
                        .path("/singlepages/stats")
                        .queryParam("labelSelector", "content.halo.run/deleted=false")
                        .queryParam("visible", "PUBLIC")
                        .queryParam("keyword", "halo")
                        .build())
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.all")
                .isEqualTo(8)
                .jsonPath("$.published")
                .isEqualTo(5)
                .jsonPath("$.draft")
                .isEqualTo(3);

        var queryCaptor = ArgumentCaptor.forClass(SinglePageQuery.class);
        verify(singlePageService).getStatusCounts(queryCaptor.capture());
        assertThat(queryCaptor.getValue().getLabelSelector()).containsExactly("content.halo.run/deleted=false");
        assertThat(queryCaptor
                        .getValue()
                        .toListOptionsWithoutPublishPhase()
                        .toCondition()
                        .toString())
                .contains("spec.visible", "PUBLIC");
    }

    @Test
    void fetchContent() {
        var page = pageWithName("page-1");
        page.getSpec().setBaseSnapshot("snap-base");
        when(client.fetch(eq(SinglePage.class), eq("page-1"))).thenReturn(Mono.just(page));
        when(singlePageService.getContent(eq("snap-A"), eq("snap-base"), eq(Ref.of(page))))
                .thenReturn(Mono.just(ContentWrapper.builder()
                        .snapshotName("snap-A")
                        .raw("<p>raw</p>")
                        .content("<p>hello page</p>")
                        .rawType("HTML")
                        .build()));

        webTestClient
                .get()
                .uri(uriBuilder -> uriBuilder
                        .path("/singlepages/page-1/content")
                        .queryParam("snapshotName", "snap-A")
                        .build())
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.snapshotName")
                .isEqualTo("snap-A")
                .jsonPath("$.content")
                .isEqualTo("<p>hello page</p>");
    }

    @Test
    void fetchContentReturnsNotFoundWhenContentIsEmpty() {
        var page = pageWithName("page-1");
        page.getSpec().setBaseSnapshot("snap-base");
        when(client.fetch(eq(SinglePage.class), eq("page-1"))).thenReturn(Mono.just(page));
        when(singlePageService.getContent(eq("other-snap"), eq("snap-base"), eq(Ref.of(page))))
                .thenReturn(Mono.empty());

        webTestClient
                .get()
                .uri(uriBuilder -> uriBuilder
                        .path("/singlepages/page-1/content")
                        .queryParam("snapshotName", "other-snap")
                        .build())
                .exchange()
                .expectStatus()
                .isNotFound();
    }

    @Test
    void publishRetryOnOptimisticLockingFailure() {
        var page = new SinglePage();
        page.setMetadata(new Metadata());
        page.getMetadata().setName("page-1");
        page.setSpec(new SinglePage.SinglePageSpec());
        when(client.get(eq(SinglePage.class), eq("page-1"))).thenReturn(Mono.just(page));

        when(client.update(any(SinglePage.class)))
                .thenReturn(Mono.error(new OptimisticLockingFailureException("fake-error")));

        // Send request
        webTestClient
                .put()
                .uri("/singlepages/{name}/publish?async=false", "page-1")
                .exchange()
                .expectStatus()
                .is5xxServerError();

        // Verify WebClient retry behavior
        verify(client, times(6)).get(eq(SinglePage.class), eq("page-1"));
        verify(client, times(6)).update(any(SinglePage.class));
    }

    @Test
    void publishSuccess() {
        var page = new SinglePage();
        page.setMetadata(new Metadata());
        page.getMetadata().setName("page-1");
        page.setSpec(new SinglePage.SinglePageSpec());

        when(client.get(eq(SinglePage.class), eq("page-1"))).thenReturn(Mono.just(page));
        when(client.fetch(eq(SinglePage.class), eq("page-1"))).thenReturn(Mono.empty());

        when(client.update(any(SinglePage.class))).thenReturn(Mono.just(page));

        // Send request
        webTestClient
                .put()
                .uri("/singlepages/{name}/publish?async=false", "page-1")
                .exchange()
                .expectStatus()
                .is2xxSuccessful();

        // Verify WebClient retry behavior
        verify(client, times(1)).get(eq(SinglePage.class), eq("page-1"));
        verify(client, times(1)).update(any(SinglePage.class));
    }

    SinglePage pageWithName(String name) {
        var page = new SinglePage();
        page.setKind(SinglePage.KIND);
        page.setApiVersion(TestPost.getApiVersion(SinglePage.class));
        page.setMetadata(new Metadata());
        page.getMetadata().setName(name);
        page.setSpec(new SinglePage.SinglePageSpec());
        return page;
    }

    SinglePage singlePage(String name) {
        var page = new SinglePage();
        var metadata = new Metadata();
        metadata.setName(name);
        page.setMetadata(metadata);
        page.setSpec(new SinglePage.SinglePageSpec());
        return page;
    }

    SinglePageRequest singlePageRequest(SinglePage page) {
        return new SinglePageRequest(page, new ContentUpdateParam(null, "B", "<p>B</p>", "MARKDOWN"));
    }
}
