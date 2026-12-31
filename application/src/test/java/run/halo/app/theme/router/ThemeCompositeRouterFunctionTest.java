package run.halo.app.theme.router;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.i18n.SimpleLocaleContext;
import org.springframework.data.domain.Sort;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.server.HandlerStrategies;
import org.springframework.web.reactive.function.server.RequestPredicates;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerResponse;
import org.springframework.web.reactive.result.view.ViewResolver;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.i18n.LocaleContextResolver;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import run.halo.app.content.PostService;
import run.halo.app.content.TestPost;
import run.halo.app.core.extension.content.Category;
import run.halo.app.core.extension.content.Post;
import run.halo.app.extension.ListOptions;
import run.halo.app.extension.ListResult;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.MetadataUtil;
import run.halo.app.extension.ReactiveExtensionClient;
import run.halo.app.extension.index.query.Queries;
import run.halo.app.extension.router.selector.FieldSelector;
import run.halo.app.infra.SystemConfigFetcher;
import run.halo.app.infra.SystemSetting;
import run.halo.app.infra.SystemSetting.ThemeRouteRules;
import run.halo.app.theme.finders.PostFinder;
import run.halo.app.theme.finders.vo.PostArchiveVo;
import run.halo.app.theme.finders.vo.PostVo;
import run.halo.app.theme.router.factories.ArchiveRouteFactory;
import run.halo.app.theme.router.factories.AuthorPostsRouteFactory;
import run.halo.app.theme.router.factories.CategoriesRouteFactory;
import run.halo.app.theme.router.factories.CategoryPostRouteFactory;
import run.halo.app.theme.router.factories.IndexRouteFactory;
import run.halo.app.theme.router.factories.PostRouteFactory;
import run.halo.app.theme.router.factories.TagPostRouteFactory;
import run.halo.app.theme.router.factories.TagsRouteFactory;

@ExtendWith(MockitoExtension.class)
class ThemeCompositeRouterFunctionTest {

    @Mock
    SystemConfigFetcher environmentFetcher;

    @Mock
    PostFinder postFinder;

    @Mock
    PostViewNameResolver postViewNameResolver;

    @Mock
    ReactiveExtensionClient client;

    @Mock
    ReactiveQueryPostPredicateResolver queryPostPredicateResolver;

    @Mock
    TitleVisibilityIdentifyCalculator titleVisibilityIdentifyCalculator;

    @Mock
    LocaleContextResolver localeContextResolver;

    @Mock
    PostService postService;

    @Mock
    ViewResolver viewResolver;

    @Mock
    CategoriesRouteFactory categoriesRouteFactory;

    @Mock
    CategoryPostRouteFactory categoryPostRouteFactory;

    @Mock
    TagPostRouteFactory tagPostRouteFactory;

    @Mock
    TagsRouteFactory tagsRouteFactory;

    @Mock
    AuthorPostsRouteFactory authorPostsRouteFactory;

    @Mock
    IndexRouteFactory indexRouteFactory;

    PostRouteFactory postRouteFactory;

    ArchiveRouteFactory archiveRouteFactory;

    AtomicReference<String> renderedView = new AtomicReference<>();

    @BeforeEach
    void setUp() {
        postRouteFactory = new PostRouteFactory(
                postFinder,
                postViewNameResolver,
                client,
                queryPostPredicateResolver,
                titleVisibilityIdentifyCalculator,
                localeContextResolver,
                postService);
        archiveRouteFactory = new ArchiveRouteFactory(
                postFinder, environmentFetcher, titleVisibilityIdentifyCalculator, localeContextResolver);

        lenient()
                .when(localeContextResolver.resolveLocaleContext(any()))
                .thenReturn(new SimpleLocaleContext(Locale.ROOT));
        lenient()
                .when(titleVisibilityIdentifyCalculator.calculateTitle(any(), any(), any()))
                .thenAnswer(invocation -> invocation.getArgument(0));
        lenient().when(viewResolver.resolveViewName(anyString(), any())).thenAnswer(invocation -> {
            String viewName = invocation.getArgument(0);
            return Mono.just(new EmptyView() {
                @Override
                public Mono<Void> render(Map<String, ?> model, MediaType contentType, ServerWebExchange exchange) {
                    renderedView.set(viewName);
                    return Mono.empty();
                }
            });
        });

        lenient().when(environmentFetcher.fetchPost()).thenReturn(Mono.just(new SystemSetting.Post()));
        lenient().when(categoriesRouteFactory.create(any())).thenReturn(request -> Mono.empty());
        lenient().when(categoryPostRouteFactory.create(any())).thenReturn(request -> Mono.empty());
        lenient().when(tagPostRouteFactory.create(any())).thenReturn(request -> Mono.empty());
        lenient().when(tagsRouteFactory.create(any())).thenReturn(request -> Mono.empty());
        lenient().when(authorPostsRouteFactory.create(any())).thenReturn(request -> Mono.empty());
        lenient()
                .when(indexRouteFactory.create(any()))
                .thenReturn(RouterFunctions.route(
                        RequestPredicates.GET("/"),
                        request -> ServerResponse.ok().render("index", Map.of())));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0000", "1207", "2024", "9999"})
    void shouldRenderPostForFourDigitSlug(String slug) {
        var post = postWithSlug(slug);
        stubPostLookup(post);
        stubArchiveList();

        request(ThemeRouteRules.empty())
                .get()
                .uri("/archives/" + slug)
                .exchange()
                .expectStatus()
                .isOk();

        assertThat(renderedView).hasValue("post");
        verify(client, times(1)).listAll(eq(Post.class), any(ListOptions.class), any(Sort.class));
        verify(postFinder, times(1)).getByName(post.getMetadata().getName());
        verify(postFinder, never()).archives(anyInt(), anyInt(), any(), any());
    }

    @Test
    void shouldRenderPostForNonDigitSlug() {
        var post = postWithSlug("hello-world");
        stubPostLookup(post);
        stubArchiveList();

        request(ThemeRouteRules.empty())
                .get()
                .uri("/archives/hello-world")
                .exchange()
                .expectStatus()
                .isOk();

        assertThat(renderedView).hasValue("post");
    }

    @Test
    void shouldRenderPostWithQueryString() {
        var post = postWithSlug("1207");
        stubPostLookup(post);
        stubArchiveList();

        request(ThemeRouteRules.empty())
                .get()
                .uri("/archives/1207?from=feed")
                .exchange()
                .expectStatus()
                .isOk();

        assertThat(renderedView).hasValue("post");
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "/archives",
                "/archives/page/2",
                "/archives/2024",
                "/archives/2024/page/2",
                "/archives/2024/10",
                "/archives/2024/10/page/2"
            })
    void shouldRenderAllArchiveShapesWhenPostLookupMisses(String path) {
        stubNoPostLookup();
        stubArchiveList();

        request(ThemeRouteRules.empty())
                .get()
                .uri(path)
                .exchange()
                .expectStatus()
                .isOk();

        assertThat(renderedView).hasValue("archives");
        verify(client, times("/archives/2024".equals(path) ? 1 : 0))
                .listAll(eq(Post.class), any(ListOptions.class), any(Sort.class));
        verify(postFinder, never()).getByName(anyString());
    }

    @Test
    void shouldRenderArchiveWhenLookupReturnsDifferentSlug() {
        var post = postWithSlug("1207");
        stubPostLookup(post);
        stubArchiveList();

        request(ThemeRouteRules.empty())
                .get()
                .uri("/archives/2024")
                .exchange()
                .expectStatus()
                .isOk();

        assertThat(renderedView).hasValue("archives");
        verify(client, times(1)).listAll(eq(Post.class), any(ListOptions.class), any(Sort.class));
        verify(postFinder, never()).getByName(anyString());
    }

    @Test
    void shouldKeepArchivePaginationWhenYearSlugPostExists() {
        var post = postWithSlug("2024");
        stubPostLookup(post);
        stubArchiveList();

        request(ThemeRouteRules.empty())
                .get()
                .uri("/archives/2024/page/1")
                .exchange()
                .expectStatus()
                .isOk();

        assertThat(renderedView).hasValue("archives");
        verify(client, never()).listAll(eq(Post.class), any(ListOptions.class), any(Sort.class));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "/archives/not-found",
                "/archives/2024/8",
                "/archives/2024/page/abc",
                "/archives/2024/10/page/abc"
            })
    void shouldReturnNotFoundForMissingOrInvalidPostAndArchivePaths(String path) {
        var post = postWithSlug("1207");
        stubPostLookup(post);
        stubArchiveList();

        request(ThemeRouteRules.empty())
                .get()
                .uri(path)
                .exchange()
                .expectStatus()
                .isNotFound();
    }

    @Test
    void shouldResolveConflictUnderCustomArchivePrefix() {
        var rules = ThemeRouteRules.empty();
        rules.setArchives("/blog/");
        var post = postWithSlug("2024");
        stubPostLookup(post);
        stubArchiveList();

        request(rules).get().uri("/blog/2024").exchange().expectStatus().isOk();
        assertThat(renderedView).hasValue("post");

        renderedView.set(null);
        request(rules).get().uri("/blog/2023").exchange().expectStatus().isOk();
        assertThat(renderedView).hasValue("archives");

        renderedView.set(null);
        request(rules).get().uri("/blog").exchange().expectStatus().isOk();
        assertThat(renderedView).hasValue("archives");
    }

    @Test
    void shouldResolvePostByConfiguredNamePattern() {
        var rules = ThemeRouteRules.empty();
        rules.setPost("/archives/{name}");
        var post = postWithSlug("1207");
        stubPostLookupByName(post);
        stubArchiveList();

        request(rules)
                .get()
                .uri("/archives/post-1207")
                .exchange()
                .expectStatus()
                .isOk();
        assertThat(renderedView).hasValue("post");

        renderedView.set(null);
        request(rules).get().uri("/archives/2024").exchange().expectStatus().isOk();
        assertThat(renderedView).hasValue("archives");
    }

    @Test
    void shouldResolvePostByYearAndSlugPattern() {
        var rules = ThemeRouteRules.empty();
        rules.setPost("/{year:\\d{4}}/{slug}");
        var post = postWithSlug("hello");
        MetadataUtil.nullSafeLabels(post).put(Post.ARCHIVE_YEAR_LABEL, "2024");
        stubPostLookup(post);
        stubArchiveList();

        request(rules).get().uri("/2024/hello").exchange().expectStatus().isOk();
        assertThat(renderedView).hasValue("post");

        renderedView.set(null);
        request(rules).get().uri("/2025/hello").exchange().expectStatus().isNotFound();

        renderedView.set(null);
        request(rules).get().uri("/archives/2024").exchange().expectStatus().isOk();
        assertThat(renderedView).hasValue("archives");
    }

    @Test
    void shouldResolvePostByCategoryAndSlugPattern() {
        var rules = ThemeRouteRules.empty();
        rules.setPost("/categories/{categorySlug}/{slug}");
        var post = postWithSlug("hello");
        post.getSpec().setCategories(List.of("cat-tech"));
        var category = new Category();
        category.setMetadata(new Metadata());
        category.getMetadata().setName("cat-tech");
        category.setSpec(new Category.CategorySpec());
        category.getSpec().setSlug("tech");
        when(postService.listCategories(anyList())).thenReturn(Flux.just(category));
        stubPostLookup(post);

        request(rules)
                .get()
                .uri("/categories/tech/hello")
                .exchange()
                .expectStatus()
                .isOk();
        assertThat(renderedView).hasValue("post");

        renderedView.set(null);
        request(rules)
                .get()
                .uri("/categories/default/hello")
                .exchange()
                .expectStatus()
                .isOk();
        assertThat(renderedView).hasValue("post");

        renderedView.set(null);
        request(rules)
                .get()
                .uri("/categories/other/hello")
                .exchange()
                .expectStatus()
                .isNotFound();
    }

    @Test
    void shouldPreserveQueryParamPostRouting() {
        var rules = ThemeRouteRules.empty();
        rules.setPost("/?p={slug}");
        var post = postWithSlug("1207");
        stubPostLookup(post);

        request(rules).get().uri("/?p=1207&from=feed").exchange().expectStatus().isOk();
        assertThat(renderedView).hasValue("post");

        renderedView.set(null);
        request(rules).get().uri("/?p=missing").exchange().expectStatus().isOk();
        assertThat(renderedView.get()).isNull();

        renderedView.set(null);
        request(rules).get().uri("/").exchange().expectStatus().isOk();
        assertThat(renderedView).hasValue("index");
    }

    private WebTestClient request(ThemeRouteRules rules) {
        when(environmentFetcher.fetch(eq(ThemeRouteRules.GROUP), eq(ThemeRouteRules.class)))
                .thenReturn(Mono.just(rules));
        var router = new ThemeCompositeRouterFunction(
                environmentFetcher,
                archiveRouteFactory,
                postRouteFactory,
                categoriesRouteFactory,
                categoryPostRouteFactory,
                tagPostRouteFactory,
                tagsRouteFactory,
                authorPostsRouteFactory,
                indexRouteFactory);
        router.start();
        return WebTestClient.bindToRouterFunction(router)
                .handlerStrategies(
                        HandlerStrategies.builder().viewResolver(viewResolver).build())
                .build();
    }

    private void stubPostLookup(Post post) {
        var listOptions = new ListOptions();
        listOptions.setFieldSelector(FieldSelector.of(Queries.empty()));
        lenient().when(queryPostPredicateResolver.getListOptions()).thenReturn(Mono.just(listOptions));
        lenient()
                .when(client.listAll(eq(Post.class), any(ListOptions.class), any(Sort.class)))
                .thenReturn(Flux.just(post));
        lenient().when(postFinder.getByName(post.getMetadata().getName())).thenReturn(Mono.just(PostVo.from(post)));
        lenient()
                .when(postViewNameResolver.resolveViewNameOrDefault(any(), any(PostVo.class)))
                .thenReturn(Mono.just("post"));
    }

    private void stubNoPostLookup() {
        var listOptions = new ListOptions();
        listOptions.setFieldSelector(FieldSelector.of(Queries.empty()));
        lenient().when(queryPostPredicateResolver.getListOptions()).thenReturn(Mono.just(listOptions));
        lenient()
                .when(client.listAll(eq(Post.class), any(ListOptions.class), any(Sort.class)))
                .thenReturn(Flux.empty());
    }

    private void stubPostLookupByName(Post post) {
        lenient().when(queryPostPredicateResolver.getPredicate()).thenReturn(Mono.just(p -> true));
        lenient().when(client.fetch(eq(Post.class), anyString())).thenReturn(Mono.empty());
        lenient()
                .when(client.fetch(eq(Post.class), eq(post.getMetadata().getName())))
                .thenReturn(Mono.just(post));
        lenient().when(postFinder.getByName(post.getMetadata().getName())).thenReturn(Mono.just(PostVo.from(post)));
        lenient()
                .when(postViewNameResolver.resolveViewNameOrDefault(any(), any(PostVo.class)))
                .thenReturn(Mono.just("post"));
    }

    private void stubArchiveList() {
        lenient()
                .when(postFinder.archives(anyInt(), anyInt(), any(), any()))
                .thenReturn(Mono.just(new ListResult<PostArchiveVo>(1, 10, 0, List.of())));
    }

    private static Post postWithSlug(String slug) {
        var post = TestPost.postV1();
        post.getMetadata().setName("post-" + slug);
        MetadataUtil.nullSafeLabels(post).put(Post.PUBLISHED_LABEL, "true");
        post.getSpec().setSlug(slug);
        post.getSpec().setDeleted(false);
        post.getSpec().setVisible(Post.VisibleEnum.PUBLIC);
        return post;
    }
}
