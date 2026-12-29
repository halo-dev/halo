package run.halo.app.core.endpoint.console;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;
import run.halo.app.content.ContentUpdateParam;
import run.halo.app.content.ContentWrapper;
import run.halo.app.content.PostQuery;
import run.halo.app.content.PostRequest;
import run.halo.app.content.PostService;
import run.halo.app.content.PostStatusCounts;
import run.halo.app.content.TestPost;
import run.halo.app.core.extension.content.Post;
import run.halo.app.core.extension.content.Post.PostSpec;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.ReactiveExtensionClient;
import run.halo.app.extension.Ref;

/**
 * Tests for @{@link PostEndpoint}.
 *
 * @author guqing
 * @since 2.0.0
 */
@ExtendWith(MockitoExtension.class)
class PostEndpointTest {

    @Mock
    PostService postService;

    @Mock
    ReactiveExtensionClient client;

    @Mock
    ApplicationEventPublisher eventPublisher;

    @InjectMocks
    PostEndpoint postEndpoint;

    WebTestClient webTestClient;

    @BeforeEach
    void setUp() {
        postEndpoint.setMaxAttemptsWaitForPublish(3);
        webTestClient =
                WebTestClient.bindToRouterFunction(postEndpoint.endpoint()).build();
    }

    @Test
    void draftPost() {
        when(postService.draftPost(any())).thenReturn(Mono.just(TestPost.postV1()));
        webTestClient
                .post()
                .uri("/posts")
                .bodyValue(postRequest(TestPost.postV1()))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(Post.class)
                .value(post -> assertThat(post).isEqualTo(TestPost.postV1()));
    }

    @Test
    void updatePost() {
        when(postService.updatePost(any())).thenReturn(Mono.just(TestPost.postV1()));

        webTestClient
                .put()
                .uri("/posts/post-A")
                .bodyValue(postRequest(TestPost.postV1()))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(Post.class)
                .value(post -> assertThat(post).isEqualTo(TestPost.postV1()));

        var requestCaptor = ArgumentCaptor.forClass(PostRequest.class);
        verify(postService).updatePost(requestCaptor.capture());
        assertThat(requestCaptor.getValue().contentRequest().subjectRef().getName())
                .isEqualTo("post-A");
    }

    @Test
    void shouldRejectUpdatePostWhenBodyNameDoesNotMatchPath() {
        var post = TestPost.postV1();
        post.getMetadata().setName("post-B");

        webTestClient
                .put()
                .uri("/posts/post-A")
                .bodyValue(postRequest(post))
                .exchange()
                .expectStatus()
                .isBadRequest();

        verifyNoInteractions(postService);
    }

    @Test
    void shouldRejectUpdatePostWhenBodyNameIsMissing() {
        var post = TestPost.postV1();
        post.getMetadata().setName(null);

        webTestClient
                .put()
                .uri("/posts/post-A")
                .bodyValue(postRequest(post))
                .exchange()
                .expectStatus()
                .isBadRequest();

        verifyNoInteractions(postService);
    }

    @Test
    void getPostStatusCounts() {
        when(postService.getStatusCounts(any(PostQuery.class)))
                .thenReturn(Mono.just(new PostStatusCounts(10, 6, 3, 1)));

        webTestClient
                .get()
                .uri(uriBuilder -> uriBuilder
                        .path("/posts/stats")
                        .queryParam("labelSelector", "content.halo.run/deleted=false")
                        .queryParam("keyword", "halo")
                        .build())
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.all")
                .isEqualTo(10)
                .jsonPath("$.published")
                .isEqualTo(6)
                .jsonPath("$.draft")
                .isEqualTo(3)
                .jsonPath("$.scheduled")
                .isEqualTo(1);

        var queryCaptor = ArgumentCaptor.forClass(PostQuery.class);
        verify(postService).getStatusCounts(queryCaptor.capture());
        assertThat(queryCaptor.getValue().getLabelSelector()).containsExactly("content.halo.run/deleted=false");
        assertThat(queryCaptor.getValue().getKeyword()).isEqualTo("halo");
    }

    @Test
    void fetchContent() {
        var post = TestPost.postV1();
        post.getSpec().setBaseSnapshot("snap-base");
        when(client.fetch(eq(Post.class), eq("post-A"))).thenReturn(Mono.just(post));
        when(postService.getContent(eq("snap-A"), eq("snap-base"), eq(Ref.of(post))))
                .thenReturn(Mono.just(ContentWrapper.builder()
                        .snapshotName("snap-A")
                        .raw("<p>raw</p>")
                        .content("<p>hello</p>")
                        .rawType("HTML")
                        .build()));

        webTestClient
                .get()
                .uri(uriBuilder -> uriBuilder
                        .path("/posts/post-A/content")
                        .queryParam("snapshotName", "snap-A")
                        .build())
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.snapshotName")
                .isEqualTo("snap-A")
                .jsonPath("$.content")
                .isEqualTo("<p>hello</p>");
    }

    @Test
    void fetchContentReturnsNotFoundWhenContentIsEmpty() {
        var post = TestPost.postV1();
        post.getSpec().setBaseSnapshot("snap-base");
        when(client.fetch(eq(Post.class), eq("post-A"))).thenReturn(Mono.just(post));
        when(postService.getContent(eq("other-snap"), eq("snap-base"), eq(Ref.of(post))))
                .thenReturn(Mono.empty());

        webTestClient
                .get()
                .uri(uriBuilder -> uriBuilder
                        .path("/posts/post-A/content")
                        .queryParam("snapshotName", "other-snap")
                        .build())
                .exchange()
                .expectStatus()
                .isNotFound();
    }

    @Test
    void publishRetryOnOptimisticLockingFailure() {
        var post = new Post();
        post.setMetadata(new Metadata());
        post.getMetadata().setName("post-1");
        post.setSpec(new PostSpec());
        when(client.get(eq(Post.class), eq("post-1"))).thenReturn(Mono.just(post));

        when(client.update(any(Post.class)))
                .thenReturn(Mono.error(new OptimisticLockingFailureException("fake-error")));

        // Send request
        webTestClient
                .put()
                .uri("/posts/{name}/publish?async=false", "post-1")
                .exchange()
                .expectStatus()
                .is5xxServerError();

        // Verify WebClient retry behavior
        verify(client, times(6)).get(eq(Post.class), eq("post-1"));
        verify(client, times(6)).update(any(Post.class));
    }

    @Test
    void publishSuccess() {
        var post = new Post();
        post.setMetadata(new Metadata());
        post.getMetadata().setName("post-1");
        post.setSpec(new PostSpec());

        var publishedPost = new Post();
        var publishedMetadata = new Metadata();
        publishedMetadata.setAnnotations(Map.of(Post.LAST_RELEASED_SNAPSHOT_ANNO, "my-release"));
        publishedPost.setMetadata(publishedMetadata);
        var publishedPostSpec = new PostSpec();
        publishedPostSpec.setReleaseSnapshot("my-release");
        publishedPost.setSpec(publishedPostSpec);

        when(client.get(eq(Post.class), eq("post-1")))
                .thenReturn(Mono.just(post))
                .thenReturn(Mono.just(publishedPost));

        when(client.update(any(Post.class))).thenReturn(Mono.just(post));

        // Send request
        webTestClient
                .put()
                .uri("/posts/{name}/publish?async=false", "post-1")
                .exchange()
                .expectStatus()
                .is2xxSuccessful();

        // Verify WebClient retry behavior
        verify(client, times(2)).get(eq(Post.class), eq("post-1"));
        verify(client).update(any(Post.class));
    }

    @Test
    void shouldFailIfWaitTimeoutForPublishedStatus() {
        var post = new Post();
        post.setMetadata(new Metadata());
        post.getMetadata().setName("post-1");
        post.setSpec(new PostSpec());

        var publishedPost = new Post();
        var publishedMetadata = new Metadata();
        publishedMetadata.setAnnotations(Map.of(Post.LAST_RELEASED_SNAPSHOT_ANNO, "old-my-release"));
        publishedPost.setMetadata(publishedMetadata);
        var publishedPostSpec = new PostSpec();
        publishedPostSpec.setReleaseSnapshot("my-release");
        publishedPost.setSpec(publishedPostSpec);

        when(client.get(eq(Post.class), eq("post-1")))
                .thenReturn(Mono.just(post))
                .thenReturn(Mono.just(publishedPost));

        when(client.update(any(Post.class))).thenReturn(Mono.just(post));

        // Send request
        webTestClient
                .put()
                .uri("/posts/{name}/publish?async=false", "post-1")
                .exchange()
                .expectStatus()
                .is5xxServerError();

        // Verify WebClient retry behavior
        verify(client, times(5)).get(eq(Post.class), eq("post-1"));
        verify(client).update(any(Post.class));
    }

    PostRequest postRequest(Post post) {
        return new PostRequest(post, new ContentUpdateParam(null, "B", "<p>B</p>", "MARKDOWN"));
    }
}
