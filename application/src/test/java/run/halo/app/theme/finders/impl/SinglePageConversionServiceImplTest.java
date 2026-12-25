package run.halo.app.theme.finders.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import run.halo.app.content.ContentWrapper;
import run.halo.app.content.SinglePageService;
import run.halo.app.content.TestPost;
import run.halo.app.core.extension.content.Post;
import run.halo.app.core.extension.content.SinglePage;
import run.halo.app.extension.ListOptions;
import run.halo.app.extension.ListResult;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.PageRequest;
import run.halo.app.extension.PageRequestImpl;
import run.halo.app.extension.ReactiveExtensionClient;
import run.halo.app.extension.Ref;
import run.halo.app.localization.LocalizationContext;
import run.halo.app.localization.LocalizationScope;
import run.halo.app.localization.PresentationTestSupport;
import run.halo.app.localization.ResourceLocalizationProvider;
import run.halo.app.plugin.extensionpoint.ExtensionGetter;
import run.halo.app.theme.ReactiveSinglePageContentHandler;

/**
 * Tests for {@link SinglePageConversionServiceImpl}.
 *
 * @author guqing
 * @since 2.7.0
 */
@ExtendWith(MockitoExtension.class)
class SinglePageConversionServiceImplTest {

    @Mock
    private ExtensionGetter extensionGetter;

    @Mock
    private ResourceLocalizationProvider localizationProvider;

    private SinglePageConversionServiceImpl pageConversionService;

    @Mock
    private ReactiveExtensionClient sourceClient;

    @Mock
    private SinglePageService pages;

    @BeforeEach
    void setUp() {
        pageConversionService = new SinglePageConversionServiceImpl(
                PresentationTestSupport.client(sourceClient, localizationProvider), pages, null, null, extensionGetter);
    }

    private Mono<run.halo.app.theme.finders.vo.ContentVo> readContent(SinglePage source, ContentWrapper content) {
        if (source.getSpec() == null) {
            source.setSpec(new SinglePage.SinglePageSpec());
        }
        if (source.getKind() == null) {
            source.setKind(SinglePage.KIND);
            source.setApiVersion(TestPost.getApiVersion(SinglePage.class));
        }
        source.getSpec().setVisible(run.halo.app.core.extension.content.Post.VisibleEnum.PUBLIC);
        source.getSpec().setDeleted(false);
        source.getMetadata().setLabels(Map.of(SinglePage.PUBLISHED_LABEL, "true"));
        when(sourceClient.get(SinglePage.class, source.getMetadata().getName())).thenReturn(Mono.just(source));
        when(pages.getContent(any(), any(), any())).thenReturn(Mono.just(content));
        return pageConversionService.getContent(source.getMetadata().getName());
    }

    @Test
    void listByAppliesPinnedPriorityOnlyToPinnedPages() {
        when(sourceClient.listBy(eq(SinglePage.class), any(ListOptions.class), any(PageRequest.class)))
                .thenReturn(Mono.just(ListResult.emptyResult()));

        pageConversionService
                .listBy(new ListOptions(), PageRequestImpl.of(1, 10, Sort.unsorted()))
                .as(StepVerifier::create)
                .expectNextCount(1)
                .verifyComplete();

        var pageRequestCaptor = ArgumentCaptor.forClass(PageRequest.class);
        verify(sourceClient).listBy(eq(SinglePage.class), any(ListOptions.class), pageRequestCaptor.capture());
        assertThat(pageRequestCaptor.getValue().getSort())
                .isEqualTo(Sort.by(Sort.Order.desc("spec.pinned"), Sort.Order.desc("spec.pinnedPriority")));
    }

    @Test
    void extendPageContent() {
        when(extensionGetter.getEnabledExtensions(eq(ReactiveSinglePageContentHandler.class)))
                .thenReturn(Flux.just(new PageContentHandlerB(), new PageContentHandlerA(), new PageContentHandlerC()));
        ContentWrapper contentWrapper = ContentWrapper.builder()
                .content("fake-content")
                .raw("fake-raw")
                .rawType("markdown")
                .build();
        SinglePage singlePage = new SinglePage();
        singlePage.setMetadata(new Metadata());
        singlePage.getMetadata().setName("fake-page");
        pageConversionService
                .extendPageContent(singlePage, contentWrapper)
                .as(StepVerifier::create)
                .consumeNextWith(contentVo -> {
                    assertThat(contentVo.getContent()).isEqualTo("fake-content-B-A-C");
                })
                .verifyComplete();
    }

    @Test
    void contentPreservesPrivatePageLookup() {
        var source = new SinglePage();
        source.setMetadata(new Metadata());
        source.getMetadata().setName("private");
        source.setKind(SinglePage.KIND);
        source.setApiVersion(TestPost.getApiVersion(SinglePage.class));
        source.setSpec(new SinglePage.SinglePageSpec());
        source.getSpec().setVisible(Post.VisibleEnum.PRIVATE);
        source.getSpec().setTitle("原题");
        source.getSpec().setReleaseSnapshot("released");
        source.getSpec().setBaseSnapshot("base");
        var wrapper = ContentWrapper.builder()
                .content("<p>原文</p>")
                .raw("原文")
                .rawType("markdown")
                .build();
        when(sourceClient.get(SinglePage.class, "private")).thenReturn(Mono.just(source));
        when(pages.getContent("released", "base", Ref.of(source))).thenReturn(Mono.just(wrapper));
        when(extensionGetter.getEnabledExtensions(ReactiveSinglePageContentHandler.class))
                .thenReturn(Flux.empty());
        pageConversionService
                .getContent("private")
                .as(StepVerifier::create)
                .assertNext(content -> {
                    assertThat(content.getContent()).isEqualTo("<p>原文</p>");
                    assertThat(content.getRaw()).isEqualTo("原文");
                })
                .verifyComplete();

        verify(pages).getContent("released", "base", Ref.of(source));
        assertThat(source.getSpec().getTitle()).isEqualTo("原题");
        assertThat(wrapper.getRaw()).isEqualTo("原文");
    }

    @Test
    void contentHandlerReceivesLocalizedResourceAndSourceContent() {
        var source = new SinglePage();
        var metadata = new Metadata();
        metadata.setName("content-name");
        source.setMetadata(metadata);
        source.setSpec(new SinglePage.SinglePageSpec());
        source.getSpec().setTitle("原题");
        var projected = new SinglePage();
        projected.setMetadata(metadata);
        projected.setSpec(new SinglePage.SinglePageSpec());
        projected.getSpec().setTitle("Title");
        var context = new LocalizationContext(Locale.CHINA, Locale.ENGLISH, List.of(), LocalizationScope.PUBLIC_PAGE);
        when(localizationProvider.localizeExtensions(List.of(source), context))
                .thenReturn(Mono.just(List.of(projected)));
        ReactiveSinglePageContentHandler handler = content -> {
            assertThat(content.getSinglePage().getSpec().getTitle()).isEqualTo("Title");
            assertThat(content.getContent()).isEqualTo("<p>原文</p>");
            assertThat(content.getRaw()).isEqualTo("原文");
            assertThat(content.getRawType()).isEqualTo("markdown");
            content.setContent(content.getContent() + "-processed");
            return Mono.just(content);
        };
        when(extensionGetter.getEnabledExtensions(ReactiveSinglePageContentHandler.class))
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

    static class PageContentHandlerA implements ReactiveSinglePageContentHandler {

        @Override
        public Mono<SinglePageContentContext> handle(SinglePageContentContext pageContent) {
            pageContent.setContent(pageContent.getContent() + "-A");
            return Mono.just(pageContent);
        }
    }

    static class PageContentHandlerB implements ReactiveSinglePageContentHandler {

        @Override
        public Mono<SinglePageContentContext> handle(SinglePageContentContext pageContent) {
            pageContent.setContent(pageContent.getContent() + "-B");
            return Mono.just(pageContent);
        }
    }

    static class PageContentHandlerC implements ReactiveSinglePageContentHandler {

        @Override
        public Mono<SinglePageContentContext> handle(SinglePageContentContext pageContent) {
            pageContent.setContent(pageContent.getContent() + "-C");
            return Mono.just(pageContent);
        }
    }
}
