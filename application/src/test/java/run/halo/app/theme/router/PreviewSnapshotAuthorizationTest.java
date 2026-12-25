package run.halo.app.theme.router;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.server.HandlerStrategies;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.result.view.View;
import org.springframework.web.reactive.result.view.ViewResolver;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import run.halo.app.content.CategoryService;
import run.halo.app.content.PatchUtils;
import run.halo.app.content.PostService;
import run.halo.app.content.SinglePageService;
import run.halo.app.content.TestPost;
import run.halo.app.content.impl.PostServiceImpl;
import run.halo.app.content.impl.SinglePageServiceImpl;
import run.halo.app.core.counter.CounterService;
import run.halo.app.core.extension.content.Post;
import run.halo.app.core.extension.content.SinglePage;
import run.halo.app.core.extension.content.Snapshot;
import run.halo.app.core.user.service.RoleService;
import run.halo.app.core.user.service.UserService;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.MetadataUtil;
import run.halo.app.extension.ReactiveExtensionClient;
import run.halo.app.extension.ReactivePresentationExtensionClient;
import run.halo.app.extension.Ref;
import run.halo.app.plugin.extensionpoint.ExtensionGetter;
import run.halo.app.theme.ViewNameResolver;
import run.halo.app.theme.finders.CategoryFinder;
import run.halo.app.theme.finders.ContributorFinder;
import run.halo.app.theme.finders.PostPublicQueryService;
import run.halo.app.theme.finders.SinglePageConversionService;
import run.halo.app.theme.finders.TagFinder;
import run.halo.app.theme.finders.impl.PostPublicQueryServiceImpl;
import run.halo.app.theme.finders.impl.SinglePageConversionServiceImpl;
import run.halo.app.theme.finders.vo.PostVo;
import run.halo.app.theme.finders.vo.SinglePageVo;

/** Tests for snapshot ownership checks in preview routes. */
@ExtendWith({SpringExtension.class, MockitoExtension.class})
@WithMockUser(username = "author")
class PreviewSnapshotAuthorizationTest {

    @Mock
    ReactiveExtensionClient client;

    @Mock
    ReactivePresentationExtensionClient presentationClient;

    @Mock
    TagFinder tagFinder;

    @Mock
    CategoryFinder categoryFinder;

    @Mock
    ContributorFinder contributorFinder;

    @Mock
    CounterService counterService;

    @Mock
    UserService userService;

    @Mock
    CategoryService categoryService;

    @Mock
    ExtensionGetter extensionGetter;

    @Mock
    ReactiveQueryPostPredicateResolver postPredicateResolver;

    @Mock
    ViewNameResolver viewNameResolver;

    @Mock
    PostViewNameResolver postViewNameResolver;

    @Mock
    ViewResolver viewResolver;

    @Mock
    RoleService roleService;

    PreviewRouterFunction previewRouterFunction;

    WebTestClient webTestClient;

    Map<String, Post> posts = new HashMap<>();

    Map<String, SinglePage> singlePages = new HashMap<>();

    Map<String, Snapshot> snapshots = new HashMap<>();

    @BeforeEach
    void setUp() {
        PostService postService = new PostServiceImpl(client, counterService, userService, categoryService);
        PostPublicQueryService postPublicQueryService = new PostPublicQueryServiceImpl(
                presentationClient,
                tagFinder,
                categoryFinder,
                contributorFinder,
                counterService,
                postService,
                extensionGetter,
                postPredicateResolver);
        SinglePageService singlePageService = new SinglePageServiceImpl(client, counterService, userService);
        SinglePageConversionService singlePageConversionService = new SinglePageConversionServiceImpl(
                presentationClient, singlePageService, contributorFinder, counterService, extensionGetter);
        previewRouterFunction = new PreviewRouterFunction(
                client,
                postPublicQueryService,
                viewNameResolver,
                postViewNameResolver,
                postService,
                roleService,
                singlePageConversionService);

        lenient().when(counterService.getByName(anyString())).thenReturn(Mono.empty());
        lenient().when(contributorFinder.getContributor(anyString())).thenReturn(Mono.empty());
        lenient().when(contributorFinder.getContributors(any())).thenReturn(Flux.empty());
        lenient().when(extensionGetter.getEnabledExtensions(any())).thenReturn(Flux.empty());
        lenient().when(viewResolver.resolveViewName(any(), any())).thenReturn(Mono.just(new ContentView()));
        lenient()
                .when(postViewNameResolver.resolveViewNameOrDefault(any(ServerRequest.class), any()))
                .thenReturn(Mono.just("postView"));
        lenient()
                .when(viewNameResolver.resolveViewNameOrDefault(any(ServerRequest.class), any(), any()))
                .thenReturn(Mono.just("pageView"));

        lenient()
                .when(client.fetch(eq(Post.class), anyString()))
                .thenAnswer(invocation -> Mono.justOrEmpty(posts.get(invocation.getArgument(1))));
        lenient()
                .when(client.fetch(eq(SinglePage.class), anyString()))
                .thenAnswer(invocation -> Mono.justOrEmpty(singlePages.get(invocation.getArgument(1))));
        lenient()
                .when(client.fetch(eq(Snapshot.class), anyString()))
                .thenAnswer(invocation -> Mono.justOrEmpty(snapshots.get(invocation.getArgument(1))));

        webTestClient = WebTestClient.bindToRouterFunction(previewRouterFunction.previewRouter())
                .handlerStrategies(
                        HandlerStrategies.builder().viewResolver(viewResolver).build())
                .build();
    }

    @Test
    void previewPostAllowsHeadAndCustomSnapshotsOfSamePost() {
        post("post-a", "author", "snap-a-head", "snap-a-base");
        baseSnapshot("snap-a-base", postRef("post-a"), "<p>BASE-A</p>");
        patchSnapshot("snap-a-head", postRef("post-a"), "<p>BASE-A</p>", "<p>HEAD-A</p>");
        patchSnapshot("snap-a-old", postRef("post-a"), "<p>BASE-A</p>", "<p>OLD-A</p>");

        webTestClient
                .get()
                .uri("/preview/posts/post-a")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(String.class)
                .value(body -> assertThat(body).contains("<p>HEAD-A</p>"));

        webTestClient
                .get()
                .uri("/preview/posts/post-a?snapshotName=snap-a-old")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(String.class)
                .value(body -> assertThat(body).contains("<p>OLD-A</p>"));
    }

    @Test
    void previewPostAllowsBaseSnapshotAsHeadSnapshot() {
        post("post-base", "author", "snap-base", "snap-base");
        baseSnapshot("snap-base", postRef("post-base"), "<p>BASE-ONLY</p>");

        webTestClient
                .get()
                .uri("/preview/posts/post-base")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(String.class)
                .value(body -> assertThat(body).contains("<p>BASE-ONLY</p>"));
    }

    @Test
    void previewPostRejectsSnapshotFromAnotherPost() {
        post("post-a", "author", "snap-a-head", "snap-a-base");
        baseSnapshot("snap-a-base", postRef("post-a"), "<p>BASE-A</p>");
        baseSnapshot("snap-b-base", postRef("post-b"), "<p>BASE-B</p>");
        patchSnapshot("snap-b-head", postRef("post-b"), "<p>BASE-B</p>", "<p>SECRET-POST-B</p>");

        assertPostPreviewNotFound("post-a", "snap-b-head", "SECRET-POST-B");
    }

    @Test
    void previewPostRejectsSnapshotFromSinglePage() {
        post("post-a", "author", "snap-a-head", "snap-a-base");
        baseSnapshot("snap-a-base", postRef("post-a"), "<p>BASE-A</p>");
        baseSnapshot("snap-page-base", pageRef("page-b"), "<p>PAGE-BASE</p>");
        patchSnapshot("snap-page-head", pageRef("page-b"), "<p>PAGE-BASE</p>", "<p>SECRET-PAGE-B</p>");

        assertPostPreviewNotFound("post-a", "snap-page-head", "SECRET-PAGE-B");
    }

    @Test
    void previewPostRejectsReplacedBaseSnapshot() {
        post("post-a", "author", "snap-a-head", "snap-b-base");
        baseSnapshot("snap-b-base", postRef("post-b"), "<p>BASE-B</p>");
        patchSnapshot("snap-b-head", postRef("post-b"), "<p>BASE-B</p>", "<p>SECRET-POST-B</p>");
        patchSnapshot("snap-a-head", postRef("post-a"), "<p>BASE-A</p>", "<p>HEAD-A</p>");

        assertPostPreviewNotFound("post-a", "snap-b-head", "SECRET-POST-B");
        assertPostPreviewNotFound("post-a", "snap-a-head", "BASE-B");
    }

    @Test
    void previewSinglePageAllowsHeadAndCustomSnapshotsOfSamePage() {
        singlePage("page-a", "author", "snap-pa-head", "snap-pa-base");
        baseSnapshot("snap-pa-base", pageRef("page-a"), "<p>BASE-PA</p>");
        patchSnapshot("snap-pa-head", pageRef("page-a"), "<p>BASE-PA</p>", "<p>HEAD-PA</p>");
        patchSnapshot("snap-pa-old", pageRef("page-a"), "<p>BASE-PA</p>", "<p>OLD-PA</p>");

        webTestClient
                .get()
                .uri("/preview/singlepages/page-a")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(String.class)
                .value(body -> assertThat(body).contains("<p>HEAD-PA</p>"));

        webTestClient
                .get()
                .uri("/preview/singlepages/page-a?snapshotName=snap-pa-old")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(String.class)
                .value(body -> assertThat(body).contains("<p>OLD-PA</p>"));
    }

    @Test
    void previewSinglePageRejectsSnapshotFromAnotherSinglePage() {
        singlePage("page-a", "author", "snap-pa-head", "snap-pa-base");
        baseSnapshot("snap-pa-base", pageRef("page-a"), "<p>BASE-PA</p>");
        baseSnapshot("snap-pb-base", pageRef("page-b"), "<p>BASE-PB</p>");
        patchSnapshot("snap-pb-head", pageRef("page-b"), "<p>BASE-PB</p>", "<p>SECRET-PAGE-B</p>");

        assertSinglePagePreviewNotFound("page-a", "snap-pb-head", "SECRET-PAGE-B");
    }

    @Test
    void previewSinglePageRejectsSnapshotFromPost() {
        singlePage("page-a", "author", "snap-pa-head", "snap-pa-base");
        baseSnapshot("snap-pa-base", pageRef("page-a"), "<p>BASE-PA</p>");
        baseSnapshot("snap-pb-base", postRef("post-b"), "<p>BASE-POST-B</p>");
        patchSnapshot("snap-pb-head", postRef("post-b"), "<p>BASE-POST-B</p>", "<p>SECRET-POST-B</p>");

        assertSinglePagePreviewNotFound("page-a", "snap-pb-head", "SECRET-POST-B");
    }

    @Test
    void previewSinglePageRejectsReplacedBaseSnapshot() {
        singlePage("page-a", "author", "snap-pa-head", "snap-pb-base");
        baseSnapshot("snap-pb-base", pageRef("page-b"), "<p>BASE-PB</p>");
        patchSnapshot("snap-pb-head", pageRef("page-b"), "<p>BASE-PB</p>", "<p>SECRET-PAGE-B</p>");
        patchSnapshot("snap-pa-head", pageRef("page-a"), "<p>BASE-PA</p>", "<p>HEAD-PA</p>");

        assertSinglePagePreviewNotFound("page-a", "snap-pb-head", "SECRET-PAGE-B");
        assertSinglePagePreviewNotFound("page-a", "snap-pa-head", "BASE-PB");
    }

    void assertPostPreviewNotFound(String postName, String snapshotName, String secret) {
        webTestClient
                .get()
                .uri("/preview/posts/{name}?snapshotName={snapshot}", postName, snapshotName)
                .exchange()
                .expectStatus()
                .isNotFound()
                .expectBody(String.class)
                .value(body -> assertThat(Objects.toString(body, "")).doesNotContain(secret));
    }

    void assertSinglePagePreviewNotFound(String pageName, String snapshotName, String secret) {
        webTestClient
                .get()
                .uri("/preview/singlepages/{name}?snapshotName={snapshot}", pageName, snapshotName)
                .exchange()
                .expectStatus()
                .isNotFound()
                .expectBody(String.class)
                .value(body -> assertThat(Objects.toString(body, "")).doesNotContain(secret));
    }

    Post post(String name, String owner, String headSnapshot, String baseSnapshot) {
        var post = new Post();
        var metadata = new Metadata();
        metadata.setName(name);
        post.setMetadata(metadata);
        post.setKind(Post.KIND);
        post.setApiVersion(TestPost.getApiVersion(Post.class));
        post.setSpec(new Post.PostSpec());
        post.getSpec().setTitle(name);
        post.getSpec().setSlug(name);
        post.getSpec().setOwner(owner);
        post.getSpec().setHeadSnapshot(headSnapshot);
        post.getSpec().setBaseSnapshot(baseSnapshot);
        post.getStatusOrDefault().setContributors(List.of(owner));
        posts.put(name, post);
        return post;
    }

    SinglePage singlePage(String name, String owner, String headSnapshot, String baseSnapshot) {
        var page = new SinglePage();
        var metadata = new Metadata();
        metadata.setName(name);
        page.setMetadata(metadata);
        page.setKind(SinglePage.KIND);
        page.setApiVersion(TestPost.getApiVersion(SinglePage.class));
        page.setSpec(new SinglePage.SinglePageSpec());
        page.getSpec().setTitle(name);
        page.getSpec().setSlug(name);
        page.getSpec().setOwner(owner);
        page.getSpec().setHeadSnapshot(headSnapshot);
        page.getSpec().setBaseSnapshot(baseSnapshot);
        page.getStatusOrDefault().setContributors(List.of(owner));
        singlePages.put(name, page);
        return page;
    }

    Snapshot baseSnapshot(String name, Ref subjectRef, String content) {
        var snapshot = new Snapshot();
        var metadata = new Metadata();
        metadata.setName(name);
        snapshot.setMetadata(metadata);
        MetadataUtil.nullSafeAnnotations(snapshot).put(Snapshot.KEEP_RAW_ANNO, "true");
        snapshot.setSpec(spec(subjectRef, content, content));
        snapshots.put(name, snapshot);
        return snapshot;
    }

    Snapshot patchSnapshot(String name, Ref subjectRef, String baseContent, String content) {
        var snapshot = new Snapshot();
        var metadata = new Metadata();
        metadata.setName(name);
        snapshot.setMetadata(metadata);
        snapshot.setSpec(spec(
                subjectRef,
                PatchUtils.diffToJsonPatch(baseContent, content),
                PatchUtils.diffToJsonPatch(baseContent, content)));
        snapshots.put(name, snapshot);
        return snapshot;
    }

    Snapshot.SnapShotSpec spec(Ref subjectRef, String rawPatch, String contentPatch) {
        var spec = new Snapshot.SnapShotSpec();
        spec.setSubjectRef(subjectRef);
        spec.setRawType("HTML");
        spec.setRawPatch(rawPatch);
        spec.setContentPatch(contentPatch);
        return spec;
    }

    static Ref postRef(String name) {
        return Ref.of(name, Post.GVK);
    }

    static Ref pageRef(String name) {
        return Ref.of(name, SinglePage.GVK);
    }

    static class ContentView implements View {
        @Override
        public Mono<Void> render(Map<String, ?> model, MediaType contentType, ServerWebExchange exchange) {
            String content = "";
            if (model.get("post") instanceof PostVo postVo && postVo.getContent() != null) {
                content = Objects.toString(postVo.getContent().getContent(), "");
            } else if (model.get("singlePage") instanceof SinglePageVo pageVo && pageVo.getContent() != null) {
                content = Objects.toString(pageVo.getContent().getContent(), "");
            }
            byte[] bytes = content.getBytes(StandardCharsets.UTF_8);
            exchange.getResponse().getHeaders().setContentType(MediaType.TEXT_HTML);
            return exchange.getResponse()
                    .writeWith(Mono.just(exchange.getResponse().bufferFactory().wrap(bytes)));
        }
    }
}
