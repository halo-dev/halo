package run.halo.app.localization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.json.JsonMapper;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;
import reactor.test.StepVerifier;
import run.halo.app.core.extension.content.Post;
import run.halo.app.core.extension.content.Tag;
import run.halo.app.extension.ConfigMap;
import run.halo.app.extension.Extension;
import run.halo.app.extension.GroupVersionKind;
import run.halo.app.extension.ListResult;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.PageRequest;
import run.halo.app.extension.PageRequestImpl;
import run.halo.app.extension.Ref;
import run.halo.app.plugin.extensionpoint.ExtensionGetter;

class DefaultResourcePresentationServiceTest {
    private static final GroupVersionKind PRODUCT_GVK =
            new GroupVersionKind("ecommerce.halo.run", "v1alpha1", "Product");

    private final JsonMapper mapper = JsonMapper.builder().findAndAddModules().build();
    private final ExtensionGetter extensions = mock(ExtensionGetter.class);
    private final ResourceLocalizationProvider provider = mock(ResourceLocalizationProvider.class);
    private final DefaultResourcePresentationService service =
            new DefaultResourcePresentationService(extensions, mapper);
    private final LocalizationContext english =
            new LocalizationContext(Locale.CHINESE, Locale.ENGLISH, List.of(), LocalizationScope.PUBLIC_API);
    private final Product source = new Product("prod-1", "源标题", "/original.png", new BigDecimal("15.00"));
    private final Function<Product, Ref> productRef = item -> Ref.of(item.id(), PRODUCT_GVK);

    @BeforeEach
    void setup() {
        when(extensions.getEnabledExtension(ResourceLocalizationProvider.class)).thenReturn(Mono.just(provider));
        doAnswer(invocation -> Mono.justOrEmpty(invocation.getArgument(0)))
                .when(provider)
                .localizeObjects(any(), any(), any());
        doAnswer(invocation -> Mono.justOrEmpty(invocation.getArgument(0)))
                .when(provider)
                .localizeExtensions(any(), any());
    }

    @Test
    void presentsDetachedDtoObjectsAndPreservesOriginalValues() {
        when(provider.localizeObjects(any(), any(), any())).thenAnswer(invocation -> {
            List<Product> batch = invocation.getArgument(0);
            Function<Product, Ref> refExtractor = invocation.getArgument(1);
            var localized = batch.stream()
                    .map(item -> {
                        assertThat(refExtractor.apply(item)).isEqualTo(Ref.of("prod-1", PRODUCT_GVK));
                        return new Product(item.id(), "Translated title", "/english.png", item.price());
                    })
                    .toList();
            return Mono.just(localized);
        });

        StepVerifier.create(service.presentObject(source, productRef)
                        .contextWrite(context -> context.put(LocalizationContext.class, english)))
                .assertNext(value -> {
                    assertThat(value.title()).isEqualTo("Translated title");
                    assertThat(value.image()).isEqualTo("/english.png");
                    assertThat(value.price()).isEqualTo(source.price());
                    assertThat(value.id()).isEqualTo(source.id());
                    assertThat(source.title()).isEqualTo("源标题");
                    assertThat(source.image()).isEqualTo("/original.png");
                })
                .verifyComplete();
    }

    @Test
    void rawConsoleAndInternalScopesDoNotProject() {
        assertThat(service.presentObject(source, productRef).block()).isSameAs(source);
        for (var scope :
                List.of(LocalizationScope.CONSOLE, LocalizationScope.INTERNAL, LocalizationScope.SEARCH_INDEX)) {
            var context = new LocalizationContext(Locale.CHINESE, Locale.ENGLISH, List.of(), scope);
            assertThat(service.presentObject(source, productRef)
                            .contextWrite(view -> view.put(LocalizationContext.class, context))
                            .block())
                    .isSameAs(source);
        }
        verifyNoInteractions(provider);
    }

    @Test
    void derivedUrlsArePresentedOnlyForPublicConsumers() {
        var sourceUrl = "/archives/hello";
        when(provider.localizeUrl(sourceUrl, english)).thenReturn("/en/archives/hello");

        StepVerifier.create(service.presentUrl(sourceUrl)
                        .contextWrite(view -> view.put(LocalizationContext.class, english)))
                .expectNext("/en/archives/hello")
                .verifyComplete();

        var console = new LocalizationContext(Locale.CHINESE, Locale.ENGLISH, List.of(), LocalizationScope.CONSOLE);
        StepVerifier.create(service.presentUrl(sourceUrl)
                        .contextWrite(view -> view.put(LocalizationContext.class, console)))
                .expectNext(sourceUrl)
                .verifyComplete();
        verify(provider, times(1)).localizeUrl(sourceUrl, english);
    }

    @Test
    void derivedUrlPresentationFailuresReturnTheSourceUrl() {
        var sourceUrl = "/archives/hello";
        when(provider.localizeUrl(sourceUrl, english)).thenThrow(new IllegalStateException("Unavailable"));

        StepVerifier.create(service.presentUrl(sourceUrl)
                        .contextWrite(view -> view.put(LocalizationContext.class, english)))
                .expectNext(sourceUrl)
                .verifyComplete();
    }

    @Test
    void preservesPageMetadataAndBatchesObjectsWithoutReordering() {
        var sources = new ArrayList<Product>();
        for (int i = 0; i < 205; i++) {
            sources.add(new Product(Integer.toString(i), "标题", "/a.png", BigDecimal.ONE));
        }
        var result = list(sources, PageRequestImpl.of(3, 205))
                .contextWrite(view -> view.put(LocalizationContext.class, english))
                .block();
        assertThat(result).isNotNull();
        assertThat(result.getPage()).isEqualTo(3);
        assertThat(result.getSize()).isEqualTo(205);
        assertThat(result.getTotal()).isEqualTo(999);
        assertThat(result.getItems()).containsExactlyElementsOf(sources);
        verify(provider, times(3)).localizeObjects(any(), any(), any());
    }

    @Test
    void routesConfigMapsInExtensionBatchesToLocalizeSettings() {
        var post = post("post-1", "源文章");
        var configMap = configMap("theme-settings", "欢迎");
        when(provider.localizeExtensions(any(), any())).thenAnswer(invocation -> {
            List<Extension> batch = invocation.getArgument(0);
            assertThat(batch).containsExactly(post);
            var translated = post("post-1", "Translated Post");
            return Mono.just(List.of(translated));
        });
        when(provider.localizeSettings(any(), any())).thenAnswer(invocation -> {
            ConfigMap copy = invocation.getArgument(0);
            copy.putDataItem("notice", "Welcome");
            return Mono.just(copy);
        });

        var result = service.presentAll(List.<Extension>of(post, configMap))
                .contextWrite(view -> view.put(LocalizationContext.class, english))
                .block();

        assertThat(result).hasSize(2);
        assertThat(((Post) result.get(0)).getSpec().getTitle()).isEqualTo("Translated Post");
        assertThat(((ConfigMap) result.get(1)).getData()).containsEntry("notice", "Welcome");
        assertThat(configMap.getData()).containsEntry("notice", "欢迎");
    }

    @Test
    void concurrentLanguagesDoNotSharePresentationValues() {
        when(provider.localizeObjects(any(), any(), any())).thenAnswer(invocation -> {
            List<Product> batch = invocation.getArgument(0);
            LocalizationContext context = invocation.getArgument(2);
            return Mono.just(batch.stream()
                    .map(item ->
                            new Product(item.id(), context.targetLocale().toLanguageTag(), item.image(), item.price()))
                    .toList());
        });
        var japanese =
                new LocalizationContext(Locale.CHINESE, Locale.JAPANESE, List.of(), LocalizationScope.PUBLIC_API);
        var results = Mono.zip(
                        service.presentObject(source, productRef)
                                .contextWrite(view -> view.put(LocalizationContext.class, english)),
                        service.presentObject(source, productRef)
                                .contextWrite(view -> view.put(LocalizationContext.class, japanese)))
                .block();
        assertThat(results).isNotNull();
        assertThat(results.getT1().title()).isEqualTo("en");
        assertThat(results.getT2().title()).isEqualTo("ja");
        assertThat(source.title()).isEqualTo("源标题");
    }

    @Test
    void providerReadsCannotRecursivelyInheritPresentationContext() {
        when(provider.localizeObjects(any(), any(), any()))
                .thenAnswer(invocation -> Mono.deferContextual(context -> {
                    assertThat(context.hasKey(LocalizationContext.class)).isFalse();
                    return Mono.just(invocation.getArgument(0));
                }));
        service.presentObject(source, productRef)
                .contextWrite(view -> view.put(LocalizationContext.class, english))
                .block();
        verify(provider).localizeObjects(any(), any(), any());
    }

    @Test
    void rejectsWrongBatchSizeAndNullElementsAndFallsBackToSource() {
        when(provider.localizeObjects(any(), any(), any())).thenReturn(Mono.just(List.of()));
        var mismatched = service.presentObjects(List.of(source), productRef)
                .contextWrite(view -> view.put(LocalizationContext.class, english))
                .block();
        assertThat(mismatched).containsExactly(source);

        var listWithNull = new ArrayList<Product>();
        listWithNull.add(null);
        doReturn(Mono.just(listWithNull)).when(provider).localizeObjects(any(), any(), any());
        var withNull = service.presentObjects(List.of(source), productRef)
                .contextWrite(view -> view.put(LocalizationContext.class, english))
                .block();
        assertThat(withNull).containsExactly(source);
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void rejectsWrongElementTypesForExtensionsAndObjectsAndFallsBackToSource() {
        var post = post("post-1", "源文章");
        var wrongExtension = new Tag();
        wrongExtension.setMetadata(new Metadata());
        wrongExtension.getMetadata().setName("tag-1");
        doReturn(Mono.just((List) List.of(wrongExtension))).when(provider).localizeExtensions(any(), any());

        var presentedPost = service.present(post)
                .contextWrite(view -> view.put(LocalizationContext.class, english))
                .block();
        assertThat(presentedPost).isSameAs(post);

        doReturn(Mono.just((List) List.of("wrong-dto-type"))).when(provider).localizeObjects(any(), any(), any());
        var presentedObject = service.presentObject(source, productRef)
                .contextWrite(view -> view.put(LocalizationContext.class, english))
                .block();
        assertThat(presentedObject).isSameAs(source);
    }

    @Test
    void slowProviderTripsCircuitSoSubsequentCallsFailFastAndRecover() {
        var clock = new AtomicLong(1_000_000L);
        var guarded = new DefaultResourcePresentationService(
                extensions, mapper, Duration.ofMillis(40), Duration.ofSeconds(10), clock::get);
        var post = post("post-1", "源文章");
        var settings = configMap("theme-settings", "欢迎");
        var calls = new AtomicInteger(0);

        when(provider.localizeExtensions(any(), any())).thenAnswer(invocation -> {
            calls.incrementAndGet();
            return Mono.never();
        });
        when(provider.localizeSettings(any(), any())).thenAnswer(invocation -> {
            calls.incrementAndGet();
            return Mono.never();
        });
        when(provider.localizeUrl(any(), any())).thenAnswer(invocation -> {
            calls.incrementAndGet();
            return "/en/archives/hello";
        });

        for (int i = 0; i < 20; i++) {
            assertThat(guarded.present(post)
                            .contextWrite(view -> view.put(LocalizationContext.class, english))
                            .block())
                    .isSameAs(post);
        }
        assertThat(guarded.presentSettings(settings)
                        .contextWrite(view -> view.put(LocalizationContext.class, english))
                        .block())
                .isSameAs(settings);
        assertThat(guarded.presentUrl("/archives/hello")
                        .contextWrite(view -> view.put(LocalizationContext.class, english))
                        .block())
                .isEqualTo("/archives/hello");
        assertThat(calls.get()).isEqualTo(1);

        // Advance past circuit open window and verify recovery on next probe.
        clock.addAndGet(Duration.ofSeconds(11).toNanos());
        var translated = post("post-1", "Translated");
        doAnswer(invocation -> {
                    calls.incrementAndGet();
                    return Mono.just(List.of(translated));
                })
                .when(provider)
                .localizeExtensions(any(), any());

        assertThat(guarded.present(post)
                        .contextWrite(view -> view.put(LocalizationContext.class, english))
                        .block())
                .isSameAs(translated);
        assertThat(guarded.presentUrl("/archives/hello")
                        .contextWrite(view -> view.put(LocalizationContext.class, english))
                        .block())
                .isEqualTo("/en/archives/hello");
        assertThat(calls.get()).isEqualTo(3);
    }

    @Test
    void consecutiveErrorsTripCircuitAndHalfOpenAllowsOnlySingleProbe() {
        var clock = new AtomicLong(1_000_000L);
        var guarded = new DefaultResourcePresentationService(
                extensions, mapper, Duration.ofSeconds(2), Duration.ofSeconds(10), clock::get);
        var post = post("post-1", "源文章");
        var calls = new AtomicInteger(0);

        when(provider.localizeExtensions(any(), any())).thenAnswer(invocation -> {
            calls.incrementAndGet();
            return Mono.error(new IllegalStateException("Provider down"));
        });

        for (int i = 0; i < 5; i++) {
            assertThat(guarded.present(post)
                            .contextWrite(view -> view.put(LocalizationContext.class, english))
                            .block())
                    .isSameAs(post);
        }
        // Opens after 3 consecutive errors; calls 4 and 5 bypass provider.
        assertThat(calls.get()).isEqualTo(3);

        // Half-open allows only one probe while in-flight; concurrent calls fall back immediately.
        clock.addAndGet(Duration.ofSeconds(11).toNanos());
        Sinks.One<List<Post>> probeSink = Sinks.one();
        var translated = post("post-1", "Recovered");
        doAnswer(invocation -> {
                    calls.incrementAndGet();
                    return probeSink.asMono();
                })
                .when(provider)
                .localizeExtensions(any(), any());

        var probeMono = guarded.present(post)
                .contextWrite(view -> view.put(LocalizationContext.class, english))
                .toFuture();
        assertThat(guarded.present(post)
                        .contextWrite(view -> view.put(LocalizationContext.class, english))
                        .block())
                .isSameAs(post);
        assertThat(calls.get()).isEqualTo(4);

        probeSink.tryEmitValue(List.of(translated));
        assertThat(probeMono.join()).isSameAs(translated);
    }

    @Test
    void cancelledHalfOpenProbeReleasesProbeSlot() {
        var clock = new AtomicLong(1_000_000L);
        var guarded = new DefaultResourcePresentationService(
                extensions, mapper, Duration.ofMillis(40), Duration.ofSeconds(10), clock::get);
        var post = post("post-1", "源文章");

        when(provider.localizeExtensions(any(), any())).thenReturn(Mono.never());
        assertThat(guarded.present(post)
                        .contextWrite(view -> view.put(LocalizationContext.class, english))
                        .block())
                .isSameAs(post);

        clock.addAndGet(Duration.ofSeconds(11).toNanos());
        Sinks.One<List<Extension>> cancelledProbe = Sinks.one();
        when(provider.localizeExtensions(any(), any())).thenReturn(cancelledProbe.asMono());

        var subscription = guarded.present(post)
                .contextWrite(view -> view.put(LocalizationContext.class, english))
                .subscribe();
        subscription.dispose();

        var translated = post("post-1", "Recovered after cancel");
        when(provider.localizeExtensions(any(), any())).thenReturn(Mono.just(List.of(translated)));
        assertThat(guarded.present(post)
                        .contextWrite(view -> view.put(LocalizationContext.class, english))
                        .block())
                .isSameAs(translated);
    }

    @Test
    void slowExtensionLocalizationHasBoundedTimeoutFallback() {
        var post = post("post-1", "源文章");
        when(provider.localizeExtensions(any(), any())).thenReturn(Mono.never());

        StepVerifier.withVirtualTime(
                        () -> service.present(post).contextWrite(view -> view.put(LocalizationContext.class, english)))
                .thenAwait(Duration.ofSeconds(3))
                .expectNext(post)
                .verifyComplete();
    }

    @Test
    void streamPresentationBatchesWithoutReordering() {
        var posts = List.of(post("p1", "一"), post("p2", "二"));
        when(provider.localizeExtensions(any(), any())).thenAnswer(invocation -> {
            List<Post> batch = invocation.getArgument(0);
            return Mono.just(batch.stream()
                    .map(p ->
                            post(p.getMetadata().getName(), "EN:" + p.getSpec().getTitle()))
                    .toList());
        });

        StepVerifier.create(service.presentAll(Flux.fromIterable(posts))
                        .contextWrite(view -> view.put(LocalizationContext.class, english)))
                .assertNext(p -> assertThat(p.getSpec().getTitle()).isEqualTo("EN:一"))
                .assertNext(p -> assertThat(p.getSpec().getTitle()).isEqualTo("EN:二"))
                .verifyComplete();
    }

    @Test
    void nullSingleSourcesCompleteEmptyWithoutCallingProvider() {
        StepVerifier.create(
                        service.present((Post) null).contextWrite(view -> view.put(LocalizationContext.class, english)))
                .verifyComplete();
        StepVerifier.create(service.presentObject((Product) null, productRef)
                        .contextWrite(view -> view.put(LocalizationContext.class, english)))
                .verifyComplete();
        verifyNoInteractions(provider);
    }

    @Test
    void retainsSourceSettingsWhenProviderReturnsNullData() {
        var config = configMap("theme-settings", "欢迎");
        var emptyConfig = new ConfigMap();
        emptyConfig.setMetadata(new Metadata());
        emptyConfig.getMetadata().setName("theme-settings");
        when(provider.localizeSettings(any(), any())).thenReturn(Mono.just(emptyConfig));

        var result = service.presentSettings(config)
                .contextWrite(view -> view.put(LocalizationContext.class, english))
                .block();

        assertThat(result).isSameAs(config);
        assertThat(result.getData()).containsEntry("notice", "欢迎");
    }

    @Test
    void handlesNullListsAndNullElementsSafely() {
        StepVerifier.create(service.presentAll((List<Post>) null)
                        .contextWrite(view -> view.put(LocalizationContext.class, english)))
                .verifyComplete();
        StepVerifier.create(service.presentObjects(null, productRef)
                        .contextWrite(view -> view.put(LocalizationContext.class, english)))
                .verifyComplete();

        var withNull = new ArrayList<Product>();
        withNull.add(source);
        withNull.add(null);
        var result = service.presentObjects(withNull, productRef)
                .contextWrite(view -> view.put(LocalizationContext.class, english))
                .block();
        assertThat(result).containsExactly(source, null);
    }

    private Mono<ListResult<Product>> list(List<Product> sources, PageRequest page) {
        return service.presentObjects(sources, productRef)
                .map(items -> new ListResult<>(page.getPageNumber(), page.getPageSize(), 999, items));
    }

    private static Post post(String name, String title) {
        var post = new Post();
        var metadata = new Metadata();
        metadata.setName(name);
        post.setMetadata(metadata);
        var spec = new Post.PostSpec();
        spec.setTitle(title);
        post.setSpec(spec);
        return post;
    }

    private static ConfigMap configMap(String name, String notice) {
        var configMap = new ConfigMap();
        var metadata = new Metadata();
        metadata.setName(name);
        configMap.setMetadata(metadata);
        configMap.setData(new LinkedHashMap<>(Map.of("notice", notice)));
        return configMap;
    }

    record Product(String id, String title, String image, BigDecimal price) {}
}
