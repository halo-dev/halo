package run.halo.app.theme.finders.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Predicate;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import run.halo.app.content.PostService;
import run.halo.app.core.counter.CounterService;
import run.halo.app.core.extension.content.Post;
import run.halo.app.extension.*;
import run.halo.app.localization.LocalizationContext;
import run.halo.app.localization.LocalizationScope;
import run.halo.app.localization.PresentationTestSupport;
import run.halo.app.localization.ResourceLocalizationProvider;
import run.halo.app.theme.finders.CategoryFinder;
import run.halo.app.theme.finders.ContributorFinder;
import run.halo.app.theme.finders.PostPublicQueryService;
import run.halo.app.theme.finders.TagFinder;
import run.halo.app.theme.finders.vo.ListedPostVo;
import run.halo.app.theme.finders.vo.PostArchiveVo;
import run.halo.app.theme.finders.vo.PostArchiveYearMonthVo;
import run.halo.app.theme.router.DefaultQueryPostPredicateResolver;
import run.halo.app.theme.router.ReactiveQueryPostPredicateResolver;

/**
 * Tests for {@link PostFinderImpl}.
 *
 * @author guqing
 * @since 2.0.0
 */
@ExtendWith(MockitoExtension.class)
class PostFinderImplTest {

    @Mock
    private ReactiveExtensionClient client;

    @Mock
    private CounterService counterService;

    @Mock
    private PostService postService;

    @Mock
    private CategoryFinder categoryFinder;

    @Mock
    private TagFinder tagFinder;

    @Mock
    private ContributorFinder contributorFinder;

    @Mock
    private PostPublicQueryService publicQueryService;

    @Mock
    ReactiveQueryPostPredicateResolver postPredicateResolver;

    @Mock
    private ResourceLocalizationProvider localizationProvider;

    private PostFinderImpl postFinder;

    @org.junit.jupiter.api.BeforeEach
    void setUp() {
        lenient()
                .when(postPredicateResolver.getPredicate())
                .thenReturn(new DefaultQueryPostPredicateResolver().getPredicate());
        lenient()
                .when(localizationProvider.localizeExtensions(anyList(), any()))
                .thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));
        postFinder = new PostFinderImpl(
                PresentationTestSupport.client(client, localizationProvider),
                publicQueryService,
                postPredicateResolver,
                org.mockito.Mockito.mock(run.halo.app.content.CategoryService.class));
    }

    @Test
    void predicate() {
        Predicate<Post> predicate =
                new DefaultQueryPostPredicateResolver().getPredicate().block();
        assertThat(predicate).isNotNull();

        List<String> strings = posts().stream()
                .filter(predicate)
                .map(post -> post.getMetadata().getName())
                .toList();
        assertThat(strings).isEqualTo(List.of("post-1", "post-2", "post-6"));
    }

    @Test
    void archives() {
        List<ListedPostVo> listedPostVos =
                postsForArchives().stream().map(ListedPostVo::from).toList();
        ListResult<ListedPostVo> listResult = new ListResult<>(1, 10, 3, listedPostVos);
        when(publicQueryService.list(any(), any(PageRequest.class))).thenReturn(Mono.just(listResult));

        ListResult<PostArchiveVo> archives = postFinder.archives(1, 10).block();
        assertThat(archives).isNotNull();

        List<PostArchiveVo> items = archives.getItems();
        assertThat(items.size()).isEqualTo(2);
        assertThat(items.get(0).getYear()).isEqualTo("2022");
        assertThat(items.get(0).getMonths().size()).isEqualTo(1);
        List<PostArchiveYearMonthVo> months = items.get(0).getMonths();
        assertThat(months.get(0).getMonth()).isEqualTo("12");
        assertThat(months.get(0).getPosts()).hasSize(2);

        assertThat(items.get(1).getYear()).isEqualTo("2021");
        assertThat(items.get(1).getMonths()).hasSize(1);
        assertThat(items.get(1).getMonths().get(0).getMonth()).isEqualTo("01");
    }

    @Test
    void shouldReturnEmptyRandomPostsIfNoPostsFound() {
        var listOptions = mock(ListOptions.class);
        when(postPredicateResolver.getListOptions()).thenReturn(Mono.just(listOptions));
        when(client.countBy(Post.class, listOptions)).thenReturn(Mono.just(0L));
        postFinder.random(10).as(StepVerifier::create).expectNext(List.of()).verifyComplete();
    }

    @Test
    void shouldReturnRandomPosts() {
        var listOptions = mock(ListOptions.class);
        when(postPredicateResolver.getListOptions()).thenReturn(Mono.just(listOptions));
        when(client.countBy(Post.class, listOptions)).thenReturn(Mono.just(100L));
        var posts = java.util.stream.IntStream.rangeClosed(1, 10)
                .mapToObj(this::post)
                .toList();
        when(client.listBy(same(Post.class), same(listOptions), isA(PageRequest.class)))
                .thenReturn(Mono.just(new ListResult<>(0, 10, 100, posts)));
        var postVos = posts.stream().map(ListedPostVo::from).toList();
        when(publicQueryService.convertToListedVos(anyList())).thenReturn(Mono.just(postVos));

        postFinder.random(10).as(StepVerifier::create).expectNext(postVos).verifyComplete();

        verify(publicQueryService).convertToListedVos(assertArg(items -> {
            assertTrue(items.containsAll(posts));
        }));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void navigationFromPrivateAnchorPreservesSourceWithoutLoadingRelations(boolean byCategory) {
        var source = stubNavigation();
        var navigation = byCategory ? postFinder.cursorByCategory("post-1") : postFinder.cursor("post-1");

        navigation
                .as(StepVerifier::create)
                .assertNext(result -> {
                    assertThat(result.previous().getSpec().getTitle())
                            .isEqualTo(source.getSpec().getTitle());
                    assertThat(result.next().getStatus().getPermalink()).isEqualTo("/post-2");
                })
                .verifyComplete();

        verifyNoInteractions(publicQueryService);
        verify(postPredicateResolver, never()).getPredicate();
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void navigationProjectsAnchorAndReturnedNeighbors(boolean byCategory) {
        var source = stubNavigation();
        var translated = post(2);
        translated.getSpec().setTitle("Translated title");
        translated.getStatus().setPermalink("/en/post-2");
        var context = new LocalizationContext(Locale.CHINA, Locale.ENGLISH, List.of(), LocalizationScope.PUBLIC_PAGE);
        when(localizationProvider.localizeExtensions(List.of(source), context))
                .thenReturn(Mono.just(List.of(translated)));
        var navigation = byCategory ? postFinder.cursorByCategory("post-1") : postFinder.cursor("post-1");

        navigation
                .contextWrite(ctx -> ctx.put(LocalizationContext.class, context))
                .as(StepVerifier::create)
                .assertNext(result -> {
                    assertThat(result.previous().getSpec().getTitle()).isEqualTo("Translated title");
                    assertThat(result.next().getStatus().getPermalink()).isEqualTo("/en/post-2");
                })
                .verifyComplete();

        verifyNoInteractions(publicQueryService);
        verify(postPredicateResolver, never()).getPredicate();
        verify(localizationProvider, times(2)).localizeExtensions(List.of(source), context);
        verify(localizationProvider, times(1))
                .localizeExtensions(
                        argThat(posts -> posts.size() == 1
                                && "post-1"
                                        .equals(posts.getFirst().getMetadata().getName())),
                        same(context));
        verifyNoMoreInteractions(localizationProvider);
        assertThat(source.getSpec().getTitle()).isEqualTo("title-2");
        assertThat(source.getStatus().getPermalink()).isEqualTo("/post-2");
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void navigationStillRequiresPublishedAnchorWithPublishTime(boolean byCategory) {
        var current = post(1);
        current.getSpec().setCategories(List.of("category"));
        current.getMetadata().getLabels().clear();
        when(client.fetch(Post.class, "post-1")).thenReturn(Mono.just(current));
        var navigation = byCategory ? postFinder.cursorByCategory("post-1") : postFinder.cursor("post-1");

        navigation
                .as(StepVerifier::create)
                .assertNext(result -> {
                    assertThat(result.hasPrevious()).isFalse();
                    assertThat(result.hasNext()).isFalse();
                })
                .verifyComplete();

        current.getMetadata().getLabels().put(Post.PUBLISHED_LABEL, "true");
        current.getSpec().setPublishTime(null);
        navigation
                .as(StepVerifier::create)
                .assertNext(result -> {
                    assertThat(result.hasPrevious()).isFalse();
                    assertThat(result.hasNext()).isFalse();
                })
                .verifyComplete();

        verifyNoInteractions(publicQueryService);
        verify(postPredicateResolver, never()).getListOptions();
    }

    private Post stubNavigation() {
        var current = post(1);
        current.getSpec().setVisible(Post.VisibleEnum.PRIVATE);
        current.getSpec().setCategories(List.of("category"));
        var adjacent = post(2);
        when(client.fetch(Post.class, "post-1")).thenReturn(Mono.just(current));
        when(postPredicateResolver.getListOptions()).thenReturn(Mono.just(new ListOptions()));
        when(client.listBy(eq(Post.class), any(ListOptions.class), any(PageRequest.class)))
                .thenReturn(Mono.just(new ListResult<>(1, 1, 1, List.of(adjacent))));
        return adjacent;
    }

    List<Post> postsForArchives() {
        Post post1 = post(1);
        post1.getSpec().setPublish(true);
        post1.getSpec().setPublishTime(Instant.parse("2021-01-01T00:00:00Z"));
        post1.getMetadata().setCreationTimestamp(Instant.now());

        Post post2 = post(2);
        post2.getSpec().setPublish(true);
        post2.getSpec().setPublishTime(Instant.parse("2022-12-01T00:00:00Z"));
        post2.getMetadata().setCreationTimestamp(Instant.now());

        Post post3 = post(3);
        post3.getSpec().setPublish(true);
        post3.getSpec().setPublishTime(Instant.parse("2022-12-03T00:00:00Z"));
        post3.getMetadata().setCreationTimestamp(Instant.now());
        return List.of(post1, post2, post3);
    }

    List<Post> posts() {
        // 置顶的排前面按 priority 排序
        // 再根据发布时间排序
        // 相同再根据名称排序
        // 6, 2, 1, 5, 4, 3
        Post post1 = post(1);
        post1.getSpec().setPinned(false);
        post1.getSpec().setPublishTime(Instant.now().plusSeconds(20));

        Post post2 = post(2);
        post2.getSpec().setPinned(true);
        post2.getSpec().setPriority(2);
        post2.getSpec().setPublishTime(Instant.now());

        Post post3 = post(3);
        post3.getSpec().setDeleted(true);
        post3.getSpec().setPublishTime(Instant.now());

        Post post4 = post(4);
        post4.getSpec().setVisible(Post.VisibleEnum.PRIVATE);
        post4.getSpec().setPublishTime(Instant.now());

        Post post5 = post(5);
        post5.getSpec().setPublish(false);
        post5.getMetadata().getLabels().clear();
        post5.getSpec().setPublishTime(Instant.now());

        Post post6 = post(6);
        post6.getSpec().setPinned(true);
        post6.getSpec().setPriority(3);
        post6.getSpec().setPublishTime(Instant.now());

        return List.of(post1, post2, post3, post4, post5, post6);
    }

    Post post(int i) {
        final Post post = new Post();
        Metadata metadata = new Metadata();
        metadata.setName("post-" + i);
        metadata.setCreationTimestamp(Instant.now());
        metadata.setAnnotations(Map.of("K1", "V1"));
        metadata.setLabels(new HashMap<>());
        metadata.getLabels().put(Post.PUBLISHED_LABEL, "true");
        post.setMetadata(metadata);

        Post.PostSpec postSpec = new Post.PostSpec();
        postSpec.setDeleted(false);
        postSpec.setAllowComment(true);
        postSpec.setPublishTime(Instant.now());
        postSpec.setPinned(false);
        postSpec.setPriority(0);
        postSpec.setPublish(true);
        postSpec.setVisible(Post.VisibleEnum.PUBLIC);
        postSpec.setTitle("title-" + i);
        postSpec.setSlug("slug-" + i);
        post.setSpec(postSpec);

        Post.PostStatus postStatus = new Post.PostStatus();
        postStatus.setPermalink("/post-" + i);
        postStatus.setContributors(List.of("contributor-1", "contributor-2"));
        postStatus.setExcerpt("hello world!");
        post.setStatus(postStatus);
        return post;
    }

    @Nested
    class PostQueryTest {

        @Test
        void toPageRequestTest() {
            var query = new PostFinderImpl.PostQuery();
            var result = query.toPageRequest();
            assertThat(result.getSort()).isEqualTo(PostFinderImpl.defaultSort());

            query.setSort(List.of("spec.publishTime,desc"));
            result = query.toPageRequest();
            assertThat(result.getSort())
                    .isEqualTo(Sort.by(Sort.Order.desc("spec.publishTime")).and(PostFinderImpl.defaultSort()));
        }

        @Test
        void toListOptionsWithPinnedTest() {
            var query = new PostFinderImpl.PostQuery();
            query.setPinned(true);

            assertThat(query.toListOptions().toCondition().toString()).isEqualTo("spec.pinned = true");
        }
    }

    @Nested
    class QueryCursorTest {

        @Test
        void readsOnlyAdjacentPosts() {
            when(postPredicateResolver.getListOptions()).thenReturn(Mono.just(new ListOptions()));
            when(client.listAllNames(eq(Post.class), any(), any()))
                    .thenReturn(Flux.just("post-1", "post-2", "post-3", "post-4"));
            when(client.fetch(Post.class, "post-3")).thenReturn(Mono.just(post(3)));
            when(client.fetch(Post.class, "post-1")).thenReturn(Mono.just(post(1)));

            var result = postFinder.cursor("post-2", Map.of()).block();

            assertThat(result).isNotNull();
            assertThat(result.previous().getMetadata().getName()).isEqualTo("post-3");
            assertThat(result.next().getMetadata().getName()).isEqualTo("post-1");
            verify(client).listAllNames(eq(Post.class), any(), any());
            verify(client).fetch(Post.class, "post-3");
            verify(client).fetch(Post.class, "post-1");
            verifyNoMoreInteractions(client);
            verifyNoInteractions(publicQueryService);
        }

        @Test
        void missingNeighborDoesNotDiscardOtherNeighbor() {
            when(postPredicateResolver.getListOptions()).thenReturn(Mono.just(new ListOptions()));
            when(client.listAllNames(eq(Post.class), any(), any())).thenReturn(Flux.just("post-1", "post-2", "post-3"));
            when(client.fetch(Post.class, "post-3")).thenReturn(Mono.empty());
            when(client.fetch(Post.class, "post-1")).thenReturn(Mono.just(post(1)));

            var result = postFinder.cursor("post-2", Map.of()).block();

            assertThat(result).isNotNull();
            assertThat(result.previous()).isNull();
            assertThat(result.next().getMetadata().getName()).isEqualTo("post-1");
        }

        @Test
        void propagatesQueryErrorsWithoutFetchingPosts() {
            var error = new IllegalStateException("Query failed");
            when(postPredicateResolver.getListOptions()).thenReturn(Mono.just(new ListOptions()));
            when(client.listAllNames(eq(Post.class), any(), any())).thenReturn(Flux.error(error));

            postFinder
                    .cursor("post-2", Map.of())
                    .as(StepVerifier::create)
                    .expectErrorMatches(actual -> actual == error)
                    .verify();

            verify(client, never()).fetch(eq(Post.class), anyString());
        }
    }

    @Nested
    class CursorByCategoryTest {

        @Test
        void withCategories_shouldFilterByPrimaryCategory() {
            var currentPost = post(1);
            currentPost.getSpec().setCategories(List.of("java", "tutorial"));
            currentPost.getSpec().setPublishTime(Instant.parse("2023-06-15T00:00:00Z"));

            when(client.fetch(Post.class, "post-1")).thenReturn(Mono.just(currentPost));

            var listOptions = ListOptions.builder().build();
            when(postPredicateResolver.getListOptions()).thenReturn(Mono.just(listOptions));

            when(client.listBy(eq(Post.class), any(ListOptions.class), any(PageRequest.class)))
                    .thenReturn(Mono.just(new ListResult<>(1, 10, 0, List.of())));

            postFinder.cursorByCategory("post-1").block();

            var listOptionsCaptor = ArgumentCaptor.forClass(ListOptions.class);
            verify(client, times(2)).listBy(eq(Post.class), listOptionsCaptor.capture(), any(PageRequest.class));

            var capturedOptions = listOptionsCaptor.getAllValues();
            for (var options : capturedOptions) {
                assertThat(options.toCondition().toString()).contains("spec.categories = java");
            }
        }

        @Test
        void withoutCategories_shouldReturnEmptyNavigation() {
            var currentPost = post(1);
            currentPost.getSpec().setCategories(null);
            currentPost.getSpec().setPublishTime(Instant.parse("2023-06-15T00:00:00Z"));

            when(client.fetch(Post.class, "post-1")).thenReturn(Mono.just(currentPost));

            var result = postFinder.cursorByCategory("post-1").block();
            assertThat(result).isNotNull();
            assertThat(result.hasPrevious()).isFalse();
            assertThat(result.hasNext()).isFalse();

            verify(client, never()).listBy(eq(Post.class), any(ListOptions.class), any(PageRequest.class));
            verify(postPredicateResolver, never()).getListOptions();
        }
    }
}
