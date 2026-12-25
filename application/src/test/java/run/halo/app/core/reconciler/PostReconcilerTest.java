package run.halo.app.core.reconciler;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.google.common.hash.Hashing;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import reactor.core.publisher.Mono;
import run.halo.app.content.*;
import run.halo.app.content.permalinks.PostPermalinkPolicy;
import run.halo.app.core.extension.content.Constant;
import run.halo.app.core.extension.content.Post;
import run.halo.app.core.extension.content.Snapshot;
import run.halo.app.core.extension.notification.Subscription;
import run.halo.app.event.post.PostPublishedEvent;
import run.halo.app.extension.ExtensionClient;
import run.halo.app.extension.Ref;
import run.halo.app.extension.controller.Reconciler;
import run.halo.app.notification.NotificationCenter;
import run.halo.app.plugin.extensionpoint.ExtensionGetter;

/**
 * Tests for {@link PostReconciler}.
 *
 * @author guqing
 * @since 2.0.0
 */
@ExtendWith(MockitoExtension.class)
class PostReconcilerTest {

    @Mock
    private ExtensionClient client;

    @Mock
    private PostPermalinkPolicy postPermalinkPolicy;

    @Mock
    private PostService postService;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @Mock
    private NotificationCenter notificationCenter;

    @Mock
    private ExtensionGetter extensionGetter;

    @InjectMocks
    private PostReconciler postReconciler;

    @BeforeEach
    void setUp() {
        lenient().when(notificationCenter.subscribe(any(), any())).thenReturn(Mono.empty());
    }

    @Test
    void reconcile() {
        String name = "post-A";
        Post post = TestPost.postV1();
        post.getSpec().setPublish(false);
        post.getSpec().setHeadSnapshot("post-A-head-snapshot");
        when(client.fetch(eq(Post.class), eq(name))).thenReturn(Optional.of(post));
        when(postService.getContent(
                        eq(post.getSpec().getReleaseSnapshot()),
                        eq(post.getSpec().getBaseSnapshot()),
                        eq(Ref.of(post))))
                .thenReturn(Mono.empty());

        Snapshot snapshotV1 = TestPost.snapshotV1();
        Snapshot snapshotV2 = TestPost.snapshotV2();
        snapshotV1.getSpec().setContributors(Set.of("guqing"));
        snapshotV2.getSpec().setContributors(Set.of("guqing", "zhangsan"));
        when(client.listAll(eq(Snapshot.class), any(), any())).thenReturn(List.of(snapshotV1, snapshotV2));

        ArgumentCaptor<Post> captor = ArgumentCaptor.forClass(Post.class);
        postReconciler.reconcile(new Reconciler.Request(name));

        verify(client, times(1)).update(captor.capture());

        verify(postPermalinkPolicy, times(1)).permalink(any());

        Post value = captor.getValue();
        assertThat(value.getStatus().getExcerpt()).isEmpty();
        assertThat(value.getStatus().getContributors()).isEqualTo(List.of("guqing", "zhangsan"));
    }

    @Test
    void shouldInvalidateExcerptCacheWhenContentUnavailable() {
        String name = "post-A";
        Post post = TestPost.postV1();
        post.getSpec().setPublish(false);
        post.getSpec().setHeadSnapshot("post-A-head-snapshot");
        post.getMetadata().setAnnotations(new HashMap<>());
        post.getMetadata().getAnnotations().put(Constant.CONTENT_CHECKSUM_ANNO, "stale-checksum:true");
        post.getStatusOrDefault().setExcerpt("cached-excerpt");
        when(client.fetch(eq(Post.class), eq(name))).thenReturn(Optional.of(post));
        when(postService.getContent(
                        eq(post.getSpec().getReleaseSnapshot()),
                        eq(post.getSpec().getBaseSnapshot()),
                        eq(Ref.of(post))))
                .thenReturn(Mono.empty());
        when(client.listAll(eq(Snapshot.class), any(), any())).thenReturn(List.of());

        ArgumentCaptor<Post> captor = ArgumentCaptor.forClass(Post.class);
        postReconciler.reconcile(new Reconciler.Request(name));

        verify(client).update(captor.capture());
        Post value = captor.getValue();
        assertThat(value.getStatus().getExcerpt()).isEmpty();
        assertThat(value.getMetadata().getAnnotations()).doesNotContainKey(Constant.CONTENT_CHECKSUM_ANNO);
    }

    @Test
    void shouldIncludeOwnerInContributorsEvenIfOwnerNeverEditedContent() {
        // https://github.com/halo-dev/halo/issues/8284
        String name = "post-A";
        Post post = TestPost.postV1();
        post.getSpec().setPublish(false);
        post.getSpec().setHeadSnapshot("post-A-head-snapshot");
        post.getSpec().setOwner("test1");
        when(client.fetch(eq(Post.class), eq(name))).thenReturn(Optional.of(post));
        when(postService.getContent(
                        eq(post.getSpec().getReleaseSnapshot()),
                        eq(post.getSpec().getBaseSnapshot()),
                        eq(Ref.of(post))))
                .thenReturn(Mono.empty());

        Snapshot snapshotV1 = TestPost.snapshotV1();
        Snapshot snapshotV2 = TestPost.snapshotV2();
        snapshotV1.getSpec().setContributors(Set.of("guqing"));
        snapshotV2.getSpec().setContributors(Set.of("guqing", "zhangsan"));
        when(client.listAll(eq(Snapshot.class), any(), any())).thenReturn(List.of(snapshotV1, snapshotV2));

        ArgumentCaptor<Post> captor = ArgumentCaptor.forClass(Post.class);
        postReconciler.reconcile(new Reconciler.Request(name));

        verify(client, times(1)).update(captor.capture());

        Post value = captor.getValue();
        assertThat(value.getStatus().getContributors()).isEqualTo(List.of("guqing", "test1", "zhangsan"));
    }

    @Test
    void shouldNotDuplicateOwnerWhenOwnerAlreadyContributed() {
        String name = "post-A";
        Post post = TestPost.postV1();
        post.getSpec().setPublish(false);
        post.getSpec().setHeadSnapshot("post-A-head-snapshot");
        post.getSpec().setOwner("guqing");
        when(client.fetch(eq(Post.class), eq(name))).thenReturn(Optional.of(post));
        when(postService.getContent(
                        eq(post.getSpec().getReleaseSnapshot()),
                        eq(post.getSpec().getBaseSnapshot()),
                        eq(Ref.of(post))))
                .thenReturn(Mono.empty());

        Snapshot snapshotV1 = TestPost.snapshotV1();
        Snapshot snapshotV2 = TestPost.snapshotV2();
        snapshotV1.getSpec().setContributors(Set.of("guqing"));
        snapshotV2.getSpec().setContributors(Set.of("guqing", "zhangsan"));
        when(client.listAll(eq(Snapshot.class), any(), any())).thenReturn(List.of(snapshotV1, snapshotV2));

        ArgumentCaptor<Post> captor = ArgumentCaptor.forClass(Post.class);
        postReconciler.reconcile(new Reconciler.Request(name));

        verify(client, times(1)).update(captor.capture());

        Post value = captor.getValue();
        assertThat(value.getStatus().getContributors()).isEqualTo(List.of("guqing", "zhangsan"));
    }

    @Test
    void shouldGenerateBlankExcerptWhenContentIsNull() {
        var name = "post-A";
        Post post = TestPost.postV1();
        post.getSpec().setPublish(true);
        post.getSpec().setHeadSnapshot("post-A-head-snapshot");
        post.getSpec().setReleaseSnapshot("post-fake-released-snapshot");
        when(client.fetch(eq(Post.class), eq(name))).thenReturn(Optional.of(post));
        when(postService.getContent(
                        eq(post.getSpec().getReleaseSnapshot()),
                        eq(post.getSpec().getBaseSnapshot()),
                        eq(Ref.of(post))))
                .thenReturn(Mono.just(ContentWrapper.builder()
                        .snapshotName(post.getSpec().getHeadSnapshot())
                        .raw(null)
                        .content(null)
                        .rawType("markdown")
                        .build()));

        Snapshot snapshotV2 = TestPost.snapshotV2();
        snapshotV2.getMetadata().setLabels(new HashMap<>());
        snapshotV2.getSpec().setContributors(Set.of("guqing", "zhangsan"));

        Snapshot snapshotV1 = TestPost.snapshotV1();
        snapshotV1.getSpec().setContributors(Set.of("guqing"));

        when(client.listAll(eq(Snapshot.class), any(), any())).thenReturn(List.of(snapshotV1, snapshotV2));

        ArgumentCaptor<Post> captor = ArgumentCaptor.forClass(Post.class);
        postReconciler.reconcile(new Reconciler.Request(name));

        verify(client, times(1)).update(captor.capture());
        Post value = captor.getValue();
        assertThat(value.getStatus().getExcerpt()).isEqualTo("");
    }

    @Test
    void reconcileExcerpt() {
        // https://github.com/halo-dev/halo/issues/2452
        String name = "post-A";
        Post post = TestPost.postV1();
        post.getSpec().setPublish(true);
        post.getSpec().setHeadSnapshot("post-A-head-snapshot");
        post.getSpec().setReleaseSnapshot("post-fake-released-snapshot");
        when(client.fetch(eq(Post.class), eq(name))).thenReturn(Optional.of(post));
        when(postService.getContent(
                        eq(post.getSpec().getReleaseSnapshot()),
                        eq(post.getSpec().getBaseSnapshot()),
                        eq(Ref.of(post))))
                .thenReturn(Mono.just(ContentWrapper.builder()
                        .snapshotName(post.getSpec().getHeadSnapshot())
                        .raw("hello world")
                        .content("<p>hello world</p>")
                        .rawType("markdown")
                        .build()));

        Snapshot snapshotV2 = TestPost.snapshotV2();
        snapshotV2.getMetadata().setLabels(new HashMap<>());
        snapshotV2.getSpec().setContributors(Set.of("guqing", "zhangsan"));

        Snapshot snapshotV1 = TestPost.snapshotV1();
        snapshotV1.getSpec().setContributors(Set.of("guqing"));

        when(extensionGetter.getEnabledExtension(eq(ExcerptGenerator.class))).thenReturn(Mono.empty());

        when(client.listAll(eq(Snapshot.class), any(), any())).thenReturn(List.of(snapshotV1, snapshotV2));

        ArgumentCaptor<Post> captor = ArgumentCaptor.forClass(Post.class);
        postReconciler.reconcile(new Reconciler.Request(name));

        verify(client, times(1)).update(captor.capture());
        Post value = captor.getValue();
        assertThat(value.getStatus().getExcerpt()).isEqualTo("hello world");
    }

    @Test
    void shouldNotSplitSurrogatePairInGeneratedExcerpt() {
        var prefix = "a".repeat(149);
        var context = new ExcerptGenerator.Context().setContent(prefix + "📘remaining");

        var excerpt =
                new PostReconciler.DefaultExcerptGenerator().generate(context).block();

        assertThat(excerpt).isEqualTo(prefix + "📘");
    }

    @Test
    void shouldRegenerateMalformedCachedExcerpt() {
        String name = "post-A";
        var prefix = "a".repeat(149);
        var content = "<p>" + prefix + "📘remaining</p>";
        Post post = TestPost.postV1();
        post.getSpec().setPublish(true);
        post.getSpec().setHeadSnapshot("post-A-head-snapshot");
        post.getSpec().setReleaseSnapshot("post-fake-released-snapshot");
        post.getMetadata().setAnnotations(new HashMap<>());
        post.getMetadata()
                .getAnnotations()
                .put(Constant.CONTENT_CHECKSUM_ANNO, Hashing.sha256().hashString(content, UTF_8) + ":true");
        post.getStatusOrDefault().setExcerpt(prefix + "\uD83D");

        when(client.fetch(eq(Post.class), eq(name))).thenReturn(Optional.of(post));
        when(postService.getContent(
                        eq(post.getSpec().getReleaseSnapshot()),
                        eq(post.getSpec().getBaseSnapshot()),
                        eq(Ref.of(post))))
                .thenReturn(Mono.just(ContentWrapper.builder()
                        .snapshotName(post.getSpec().getHeadSnapshot())
                        .raw(prefix + "📘remaining")
                        .content(content)
                        .rawType("markdown")
                        .build()));
        when(extensionGetter.getEnabledExtension(eq(ExcerptGenerator.class))).thenReturn(Mono.empty());
        when(client.listAll(eq(Snapshot.class), any(), any())).thenReturn(List.of());

        ArgumentCaptor<Post> captor = ArgumentCaptor.forClass(Post.class);
        postReconciler.reconcile(new Reconciler.Request(name));

        verify(client).update(captor.capture());
        assertThat(captor.getValue().getStatus().getExcerpt()).isEqualTo(prefix + "📘");
    }

    @Test
    void shouldRegenerateExcerptWhenAutoGenerateBecomesTrue() {
        // https://github.com/halo-dev/halo/issues/10039
        String name = "post-A";
        Post post = TestPost.postV1();
        post.getSpec().setPublish(true);
        post.getSpec().setHeadSnapshot("post-A-head-snapshot");
        post.getSpec().setReleaseSnapshot("post-fake-released-snapshot");

        // simulate a previous state where autoGenerate was false
        var oldCacheKey = "old-checksum:false";
        post.getMetadata().setAnnotations(new HashMap<>());
        post.getMetadata().getAnnotations().put(Constant.CONTENT_CHECKSUM_ANNO, oldCacheKey);

        // now switch to autoGenerate=true
        var excerpt = new Post.Excerpt();
        excerpt.setAutoGenerate(true);
        post.getSpec().setExcerpt(excerpt);

        // old excerpt that should be regenerated
        post.getStatusOrDefault().setExcerpt("old-excerpt");

        when(client.fetch(eq(Post.class), eq(name))).thenReturn(Optional.of(post));
        when(postService.getContent(
                        eq(post.getSpec().getReleaseSnapshot()),
                        eq(post.getSpec().getBaseSnapshot()),
                        eq(Ref.of(post))))
                .thenReturn(Mono.just(ContentWrapper.builder()
                        .snapshotName(post.getSpec().getHeadSnapshot())
                        .raw("hello world")
                        .content("<p>hello world</p>")
                        .rawType("markdown")
                        .build()));

        Snapshot snapshotV2 = TestPost.snapshotV2();
        snapshotV2.getMetadata().setLabels(new HashMap<>());
        snapshotV2.getSpec().setContributors(Set.of("guqing", "zhangsan"));

        Snapshot snapshotV1 = TestPost.snapshotV1();
        snapshotV1.getSpec().setContributors(Set.of("guqing"));

        when(extensionGetter.getEnabledExtension(eq(ExcerptGenerator.class))).thenReturn(Mono.empty());

        when(client.listAll(eq(Snapshot.class), any(), any())).thenReturn(List.of(snapshotV1, snapshotV2));

        ArgumentCaptor<Post> captor = ArgumentCaptor.forClass(Post.class);
        postReconciler.reconcile(new Reconciler.Request(name));

        verify(client, times(1)).update(captor.capture());
        Post value = captor.getValue();
        // should regenerate excerpt instead of returning cached old value
        assertThat(value.getStatus().getExcerpt()).isEqualTo("hello world");
        // annotation should be updated with new cache key ending with :true
        assertThat(value.getMetadata().getAnnotations().get(Constant.CONTENT_CHECKSUM_ANNO))
                .endsWith(":true");
    }

    @Nested
    class LastModifyTimeTest {
        @Test
        void reconcileLastModifyTimeWhenPostIsPublished() {
            String name = "post-A";
            Post post = TestPost.postV1();
            post.getSpec().setPublish(true);
            post.getSpec().setHeadSnapshot("post-A-head-snapshot");
            post.getSpec().setReleaseSnapshot("post-fake-released-snapshot");
            when(client.fetch(eq(Post.class), eq(name))).thenReturn(Optional.of(post));
            when(postService.getContent(
                            eq(post.getSpec().getReleaseSnapshot()),
                            eq(post.getSpec().getBaseSnapshot()),
                            eq(Ref.of(post))))
                    .thenReturn(Mono.just(ContentWrapper.builder()
                            .snapshotName(post.getSpec().getHeadSnapshot())
                            .raw("hello world")
                            .content("<p>hello world</p>")
                            .rawType("markdown")
                            .build()));
            Instant lastModifyTime = Instant.now();
            Snapshot snapshotV2 = TestPost.snapshotV2();
            snapshotV2.getSpec().setLastModifyTime(lastModifyTime);
            when(client.fetch(eq(Snapshot.class), eq(post.getSpec().getReleaseSnapshot())))
                    .thenReturn(Optional.of(snapshotV2));

            when(extensionGetter.getEnabledExtension(eq(ExcerptGenerator.class)))
                    .thenReturn(Mono.empty());

            when(client.listAll(eq(Snapshot.class), any(), any())).thenReturn(List.of());

            ArgumentCaptor<Post> captor = ArgumentCaptor.forClass(Post.class);
            postReconciler.reconcile(new Reconciler.Request(name));

            verify(client, times(1)).update(captor.capture());
            Post value = captor.getValue();
            assertThat(value.getStatus().getLastModifyTime()).isEqualTo(lastModifyTime);
            verify(eventPublisher).publishEvent(any(PostPublishedEvent.class));
        }

        @Test
        void reconcileLastModifyTimeWhenPostIsNotPublished() {
            String name = "post-A";
            Post post = TestPost.postV1();
            post.getSpec().setPublish(false);
            post.getSpec().setHeadSnapshot("post-A-head-snapshot");
            when(client.fetch(eq(Post.class), eq(name))).thenReturn(Optional.of(post));
            when(postService.getContent(
                            eq(post.getSpec().getReleaseSnapshot()),
                            eq(post.getSpec().getBaseSnapshot()),
                            eq(Ref.of(post))))
                    .thenReturn(Mono.just(ContentWrapper.builder()
                            .snapshotName(post.getSpec().getHeadSnapshot())
                            .raw("hello world")
                            .content("<p>hello world</p>")
                            .rawType("markdown")
                            .build()));

            when(extensionGetter.getEnabledExtension(eq(ExcerptGenerator.class)))
                    .thenReturn(Mono.empty());

            when(client.listAll(eq(Snapshot.class), any(), any())).thenReturn(List.of());

            ArgumentCaptor<Post> captor = ArgumentCaptor.forClass(Post.class);
            postReconciler.reconcile(new Reconciler.Request(name));

            verify(client, times(1)).update(captor.capture());
            Post value = captor.getValue();
            assertThat(value.getStatus().getLastModifyTime()).isNull();
        }
    }

    @Test
    void subscribeNewCommentNotificationTest() {
        Post post = TestPost.postV1();
        post.getSpec().setOwner("fake-user");

        postReconciler.subscribeNewCommentNotification(post);

        verify(notificationCenter)
                .subscribe(
                        assertArg(subscriber -> assertThat(subscriber.getName())
                                .isEqualTo(post.getSpec().getOwner())),
                        assertArg(argReason -> {
                            var interestReason = new Subscription.InterestReason();
                            interestReason.setReasonType(NotificationReasonConst.NEW_COMMENT_ON_POST);
                            interestReason.setExpression("props.postOwner == 'fake-user'");
                            assertThat(argReason).isEqualTo(interestReason);
                        }));
    }

    @Test
    void shouldNotSubscribeNewCommentNotificationWhenOwnerIsBlank() {
        Post post = TestPost.postV1();
        post.getSpec().setOwner("");

        postReconciler.subscribeNewCommentNotification(post);

        verifyNoInteractions(notificationCenter);
    }
}
