package run.halo.app.search;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import run.halo.app.core.extension.content.Post;
import run.halo.app.extension.Ref;
import run.halo.app.plugin.extensionpoint.ExtensionGetter;
import run.halo.app.search.event.HaloDocumentAddRequestEvent;
import run.halo.app.search.event.HaloDocumentDeleteRequestEvent;
import run.halo.app.search.event.HaloDocumentRebuildRequestEvent;
import run.halo.app.search.event.HaloDocumentRefreshRequestEvent;

@ExtendWith(MockitoExtension.class)
class HaloDocumentEventsListenerLocalizationTest {

    @Mock
    ExtensionGetter extensionGetter;

    @Mock
    SearchEngine searchEngine;

    @InjectMocks
    HaloDocumentEventsListener listener;

    @Captor
    ArgumentCaptor<Iterable<HaloDocument>> documentsCaptor;

    @Test
    void shouldExpandOriginalIntoLanguageVariants() {
        enableEngine(true);
        var source = document("source");
        variantProvider(original -> Flux.just(variant(original, "en"), variant(original, "zh-hant")));

        listener.onApplicationEvent(new HaloDocumentAddRequestEvent(this, List.of(source)));

        var documents = indexedDocuments();
        assertThat(documents)
                .extracting(HaloDocument::getId)
                .containsExactly("source", "source:locale:en", "source:locale:zh-Hant");
        assertThat(documents.get(1).getSourceId()).isEqualTo("source");
        assertThat(documents.get(1).getLocale()).isEqualTo("en");
        assertThat(documents.get(2).getLocale()).isEqualTo("zh-Hant");
        assertThat(documents)
                .allSatisfy(document -> assertThat(document.getResourceRef()).isEqualTo(Ref.of("source", Post.GVK)));
    }

    @Test
    void shouldKeepLegacyEnginesSourceOnly() {
        enableEngine(false);
        var source = document("source");

        listener.onApplicationEvent(new HaloDocumentAddRequestEvent(this, List.of(source)));

        assertThat(indexedDocuments()).containsExactly(source);
        verify(extensionGetter, never()).getEnabledExtension(HaloDocumentVariantProvider.class);
    }

    @Test
    void shouldIndexOriginalWhenVariantProviderFails() {
        enableEngine(true);
        var source = document("source");
        variantProvider(ignored -> Flux.error(new IllegalStateException("Translation provider unavailable")));

        listener.onApplicationEvent(new HaloDocumentAddRequestEvent(this, List.of(source)));

        assertThat(indexedDocuments()).containsExactly(source);
    }

    @Test
    void shouldRejectDuplicateLocalesAndIndexOriginal() {
        enableEngine(true);
        var source = document("source");
        variantProvider(original -> Flux.just(variant(original, "en"), variant(original, "EN")));

        listener.onApplicationEvent(new HaloDocumentAddRequestEvent(this, List.of(source)));

        assertThat(indexedDocuments()).containsExactly(source);
    }

    @Test
    void localizedOnlyRebuildShouldNotClearLegacyIndices() {
        enableEngine(false);
        var provider = mock(HaloDocumentVariantProvider.class);

        listener.onApplicationEvent(new HaloDocumentRebuildRequestEvent(provider));
        listener.onApplicationEvent(new HaloDocumentRebuildRequestEvent(this, true));

        verify(searchEngine, never()).deleteAll();
        verify(searchEngine, never()).addOrUpdate(any());
    }

    @Test
    void refreshRequestShouldIncrementallyReindexMatchingRefWithoutClearingIndex() {
        enableEngine(true);
        var source = document("source");
        var ref = Ref.of("source", Post.GVK);
        var docsProvider = mock(HaloDocumentsProvider.class);
        when(docsProvider.fetchByRef(ref)).thenReturn(Mono.just(source));
        when(extensionGetter.getExtensions(HaloDocumentsProvider.class)).thenReturn(Flux.just(docsProvider));
        variantProvider(original -> Flux.just(variant(original, "en")));

        listener.onApplicationEvent(new HaloDocumentRefreshRequestEvent(this, List.of(ref), true));

        verify(searchEngine, never()).deleteAll();
        assertThat(indexedDocuments()).extracting(HaloDocument::getId).containsExactly("source", "source:locale:en");
    }

    @Test
    void refreshRequestIsolatesFailingDocumentProviders() {
        enableEngine(true);
        var source = document("source");
        var ref = Ref.of("source", Post.GVK);
        var failingProvider = mock(HaloDocumentsProvider.class);
        when(failingProvider.getType()).thenReturn("broken.example.com");
        when(failingProvider.fetchByRef(ref)).thenReturn(Mono.error(new IllegalStateException("Provider boom")));
        var healthyProvider = mock(HaloDocumentsProvider.class);
        when(healthyProvider.fetchByRef(ref)).thenReturn(Mono.just(source));
        when(extensionGetter.getExtensions(HaloDocumentsProvider.class))
                .thenReturn(Flux.just(failingProvider, healthyProvider));
        variantProvider(original -> Flux.just(variant(original, "en")));

        listener.onApplicationEvent(new HaloDocumentRefreshRequestEvent(this, List.of(ref), true));

        assertThat(indexedDocuments()).extracting(HaloDocument::getId).containsExactly("source", "source:locale:en");
    }

    @Test
    void localizedOnlyRefreshShouldSkipLegacyEngine() {
        enableEngine(false);
        var ref = Ref.of("source", Post.GVK);

        listener.onApplicationEvent(new HaloDocumentRefreshRequestEvent(this, List.of(ref), true));

        verify(searchEngine, never()).addOrUpdate(any());
        verify(extensionGetter, never()).getExtensions(HaloDocumentsProvider.class);
    }

    @Test
    void concurrentRebuildAndAddShouldSerializeWithoutInterleaving() throws Exception {
        enableEngine(false);
        var rebuildStarted = new CountDownLatch(1);
        var releaseRebuild = new CountDownLatch(1);
        var timeline = Collections.synchronizedList(new ArrayList<String>());

        var docsProvider = mock(HaloDocumentsProvider.class);
        when(docsProvider.fetchAll()).thenAnswer(invocation -> {
            rebuildStarted.countDown();
            releaseRebuild.await(5, TimeUnit.SECONDS);
            return Flux.just(document("from-rebuild"));
        });
        when(extensionGetter.getExtensions(HaloDocumentsProvider.class)).thenReturn(Flux.just(docsProvider));
        doAnswer(invocation -> {
                    timeline.add("deleteAll");
                    return null;
                })
                .when(searchEngine)
                .deleteAll();
        doAnswer(invocation -> {
                    Iterable<HaloDocument> docs = invocation.getArgument(0);
                    for (var doc : docs) {
                        timeline.add("add:" + doc.getId());
                    }
                    return null;
                })
                .when(searchEngine)
                .addOrUpdate(any());

        try (var pool = Executors.newFixedThreadPool(2)) {
            var rebuildFuture =
                    pool.submit(() -> listener.onApplicationEvent(new HaloDocumentRebuildRequestEvent(this)));
            assertThat(rebuildStarted.await(5, TimeUnit.SECONDS)).isTrue();

            var addFuture = pool.submit(() -> listener.onApplicationEvent(
                    new HaloDocumentAddRequestEvent(this, List.of(document("incremental")))));
            Thread.sleep(50);
            assertThat(timeline).containsExactly("deleteAll");

            releaseRebuild.countDown();
            rebuildFuture.get(5, TimeUnit.SECONDS);
            addFuture.get(5, TimeUnit.SECONDS);
        }

        assertThat(timeline).containsExactly("deleteAll", "add:from-rebuild", "add:incremental");
    }

    @Test
    void timedOutRebuildShouldNotOverwriteSubsequentDelete() throws Exception {
        enableEngine(false);
        listener.setBufferSize(1);
        listener.setOperationTimeout(Duration.ofMillis(80));

        var batchOneStarted = new CountDownLatch(1);
        var releaseBatchOne = new CountDownLatch(1);
        var timeline = Collections.synchronizedList(new ArrayList<String>());

        var docsProvider = mock(HaloDocumentsProvider.class);
        when(docsProvider.fetchAll()).thenReturn(Flux.just(document("first"), document("second")));
        when(extensionGetter.getExtensions(HaloDocumentsProvider.class)).thenReturn(Flux.just(docsProvider));
        doAnswer(invocation -> {
                    timeline.add("deleteAll");
                    return null;
                })
                .when(searchEngine)
                .deleteAll();
        doAnswer(invocation -> {
                    Iterable<HaloDocument> docs = invocation.getArgument(0);
                    for (var doc : docs) {
                        timeline.add("add:" + doc.getId());
                        if ("first".equals(doc.getId())) {
                            batchOneStarted.countDown();
                            awaitUninterruptibly(releaseBatchOne);
                        }
                    }
                    return null;
                })
                .when(searchEngine)
                .addOrUpdate(any());
        doAnswer(invocation -> {
                    Iterable<String> ids = invocation.getArgument(0);
                    for (var id : ids) {
                        timeline.add("delete:" + id);
                    }
                    return null;
                })
                .when(searchEngine)
                .deleteDocument(any());

        try (var pool = Executors.newFixedThreadPool(2)) {
            var rebuildFuture =
                    pool.submit(() -> listener.onApplicationEvent(new HaloDocumentRebuildRequestEvent(this)));
            assertThat(batchOneStarted.await(5, TimeUnit.SECONDS)).isTrue();
            Thread.sleep(120);

            var deleteFuture = pool.submit(
                    () -> listener.onApplicationEvent(new HaloDocumentDeleteRequestEvent(this, List.of("first"))));
            Thread.sleep(50);
            assertThat(timeline).containsExactly("deleteAll", "add:first");

            releaseBatchOne.countDown();
            rebuildFuture.get(5, TimeUnit.SECONDS);
            deleteFuture.get(5, TimeUnit.SECONDS);
        }

        assertThat(timeline).containsExactly("deleteAll", "add:first", "delete:first");
    }

    @Test
    void shouldExpandOriginalWithBlankLocale() {
        enableEngine(true);
        var source = document("source");
        source.setLocale("  ");
        variantProvider(original -> Flux.just(variant(original, "en")));

        listener.onApplicationEvent(new HaloDocumentAddRequestEvent(this, List.of(source)));

        assertThat(indexedDocuments()).extracting(HaloDocument::getId).containsExactly("source", "source:locale:en");
    }

    @Test
    void refreshEventShouldDefensivelyCopyRefs() {
        var ref = Ref.of("source", Post.GVK);
        var event = new HaloDocumentRefreshRequestEvent(this, List.of(ref), true);

        ref.setName("mutated");
        event.getRefs().iterator().next().setName("mutated-again");

        assertThat(event.getRefs()).singleElement().extracting(Ref::getName).isEqualTo("source");
    }

    private static void awaitUninterruptibly(CountDownLatch latch) {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        boolean interrupted = false;
        try {
            while (true) {
                long remaining = deadline - System.nanoTime();
                if (remaining <= 0) {
                    throw new AssertionError("Timed out waiting for latch");
                }
                try {
                    if (latch.await(remaining, TimeUnit.NANOSECONDS)) {
                        return;
                    }
                } catch (InterruptedException e) {
                    interrupted = true;
                }
            }
        } finally {
            if (interrupted) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private void enableEngine(boolean localized) {
        when(searchEngine.available()).thenReturn(true);
        when(searchEngine.supportsLocalizedDocuments()).thenReturn(localized);
        when(extensionGetter.getEnabledExtension(SearchEngine.class)).thenReturn(Mono.just(searchEngine));
    }

    private void variantProvider(HaloDocumentVariantProvider provider) {
        when(extensionGetter.getEnabledExtension(HaloDocumentVariantProvider.class))
                .thenReturn(Mono.just(provider));
    }

    private List<HaloDocument> indexedDocuments() {
        verify(searchEngine).addOrUpdate(documentsCaptor.capture());
        var documents = new ArrayList<HaloDocument>();
        documentsCaptor.getValue().forEach(documents::add);
        return documents;
    }

    private static HaloDocumentVariantProvider.Variant variant(HaloDocument source, String locale) {
        return new HaloDocumentVariantProvider.Variant(
                locale,
                "Translated title " + locale,
                "Translated description " + locale,
                "Translated content " + locale,
                "/" + locale + source.getPermalink());
    }

    private static HaloDocument document(String id) {
        var document = new HaloDocument();
        document.setId(id);
        document.setMetadataName(id);
        document.setType("post.content.halo.run");
        document.setResourceRef(Ref.of(id, Post.GVK));
        document.setOwnerName("admin");
        document.setTitle("Original title");
        document.setContent("Original body");
        document.setPermalink("/archives/" + id);
        document.setCreationTimestamp(Instant.EPOCH);
        document.setPublished(true);
        document.setExposed(true);
        return document;
    }
}
