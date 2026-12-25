package run.halo.app.theme.finders.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import run.halo.app.content.ContentWrapper;
import run.halo.app.content.PostService;
import run.halo.app.content.TestPost;
import run.halo.app.core.extension.content.Post;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.ReactiveExtensionClient;
import run.halo.app.localization.LocalizationContext;
import run.halo.app.localization.LocalizationScope;
import run.halo.app.localization.PresentationTestSupport;
import run.halo.app.localization.ResourceLocalizationProvider;
import run.halo.app.plugin.extensionpoint.ExtensionGetter;
import run.halo.app.theme.ReactivePostContentHandler;

/**
 * Tests for {@link PostPublicQueryServiceImpl}.
 *
 * @author guqing
 * @since 2.7.0
 */
@ExtendWith(MockitoExtension.class)
class PostPublicQueryServiceImplTest {

    @Mock
    private ExtensionGetter extensionGetter;

    @Mock
    private ResourceLocalizationProvider localizationProvider;

    private PostPublicQueryServiceImpl postPublicQueryService;

    @Mock
    private ReactiveExtensionClient sourceClient;

    @Mock
    private PostService posts;

    @Mock
    private run.halo.app.theme.router.ReactiveQueryPostPredicateResolver predicateResolver;

    @BeforeEach
    void setUp() {
        postPublicQueryService = new PostPublicQueryServiceImpl(
                PresentationTestSupport.client(sourceClient, localizationProvider),
                null,
                null,
                null,
                null,
                posts,
                extensionGetter,
                predicateResolver);
    }

    private Mono<run.halo.app.theme.finders.vo.ContentVo> readContent(Post source, ContentWrapper content) {
        when(sourceClient.get(Post.class, source.getMetadata().getName())).thenReturn(Mono.just(source));
        when(predicateResolver.getPredicate()).thenReturn(Mono.just(post -> true));
        when(posts.getContent(any(), any(), any())).thenReturn(Mono.just(content));
        return postPublicQueryService.getContent(source.getMetadata().getName());
    }

    @Test
    void extendPostContent() {
        when(extensionGetter.getEnabledExtensions(eq(ReactivePostContentHandler.class)))
                .thenReturn(Flux.just(new PostContentHandlerB(), new PostContentHandlerA(), new PostContentHandlerC()));
        Post post = TestPost.postV1();
        post.getMetadata().setName("fake-post");
        ContentWrapper contentWrapper = ContentWrapper.builder()
                .content("fake-content")
                .raw("fake-raw")
                .rawType("markdown")
                .build();
        postPublicQueryService
                .extendPostContent(post, contentWrapper)
                .as(StepVerifier::create)
                .consumeNextWith(contentVo -> {
                    assertThat(contentVo.getContent()).isEqualTo("fake-content-B-A-C");
                })
                .verifyComplete();
    }

    @Test
    void contentHandlerReceivesLocalizedResourceAndSourceContent() {
        var source = new Post();
        var metadata = new Metadata();
        metadata.setName("content-name");
        source.setMetadata(metadata);
        source.setKind(Post.KIND);
        source.setApiVersion(TestPost.getApiVersion(Post.class));
        source.setSpec(new Post.PostSpec());
        source.getSpec().setTitle("原题");
        var projected = new Post();
        projected.setMetadata(metadata);
        projected.setSpec(new Post.PostSpec());
        projected.getSpec().setTitle("Title");
        var context = new LocalizationContext(Locale.CHINA, Locale.ENGLISH, List.of(), LocalizationScope.PUBLIC_PAGE);
        when(localizationProvider.localizeExtensions(List.of(source), context))
                .thenReturn(Mono.just(List.of(projected)));
        ReactivePostContentHandler handler = content -> {
            assertThat(content.getPost().getSpec().getTitle()).isEqualTo("Title");
            assertThat(content.getContent()).isEqualTo("<p>原文</p>");
            assertThat(content.getRaw()).isEqualTo("原文");
            assertThat(content.getRawType()).isEqualTo("markdown");
            content.setContent(content.getContent() + "-processed");
            return Mono.just(content);
        };
        when(extensionGetter.getEnabledExtensions(ReactivePostContentHandler.class))
                .thenReturn(Flux.just(handler));
        var wrapper = ContentWrapper.builder()
                .content("<p>原文</p>")
                .raw("原文")
                .rawType("markdown")
                .build();
        readContent(source, wrapper)
                .contextWrite(ctx -> ctx.put(LocalizationContext.class, context))
                .as(StepVerifier::create)
                .assertNext(content -> assertThat(content.getContent()).isEqualTo("<p>原文</p>-processed"))
                .verifyComplete();
        assertThat(source.getSpec().getTitle()).isEqualTo("原题");
    }

    static class PostContentHandlerA implements ReactivePostContentHandler {

        @Override
        public Mono<PostContentContext> handle(PostContentContext postContent) {
            postContent.setContent(postContent.getContent() + "-A");
            return Mono.just(postContent);
        }
    }

    static class PostContentHandlerB implements ReactivePostContentHandler {

        @Override
        public Mono<PostContentContext> handle(PostContentContext postContent) {
            postContent.setContent(postContent.getContent() + "-B");
            return Mono.just(postContent);
        }
    }

    static class PostContentHandlerC implements ReactivePostContentHandler {

        @Override
        public Mono<PostContentContext> handle(PostContentContext postContent) {
            postContent.setContent(postContent.getContent() + "-C");
            return Mono.just(postContent);
        }
    }
}
