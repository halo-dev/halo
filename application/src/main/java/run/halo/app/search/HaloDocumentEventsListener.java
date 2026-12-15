package run.halo.app.search;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Function;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.BeanUtils;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;
import run.halo.app.extension.Ref;
import run.halo.app.plugin.extensionpoint.ExtensionGetter;
import run.halo.app.search.event.HaloDocumentAddRequestEvent;
import run.halo.app.search.event.HaloDocumentDeleteRequestEvent;
import run.halo.app.search.event.HaloDocumentRebuildRequestEvent;
import run.halo.app.search.event.HaloDocumentRefreshRequestEvent;

@Slf4j
@Component
public class HaloDocumentEventsListener {

    private static final int MAX_VARIANTS = 100;

    private static final int MAX_CONSECUTIVE_VARIANT_FAILURES = 3;

    private static final Duration VARIANT_RESOLUTION_TIMEOUT = Duration.ofSeconds(5);

    private static final Duration BATCH_FLUSH_INTERVAL = Duration.ofSeconds(5);

    private static final Duration INDEX_OPERATION_TIMEOUT = Duration.ofMinutes(1);

    private final ExtensionGetter extensionGetter;

    private final ReentrantLock indexLock = new ReentrantLock(true);

    private final Object writeMonitor = new Object();

    private final AtomicBoolean searchEngineUnavailable = new AtomicBoolean(false);

    private int bufferSize;

    private Duration operationTimeout = INDEX_OPERATION_TIMEOUT;

    private Duration variantResolutionTimeout = VARIANT_RESOLUTION_TIMEOUT;

    private Duration batchFlushInterval = BATCH_FLUSH_INTERVAL;

    public HaloDocumentEventsListener(ExtensionGetter extensionGetter) {
        this.extensionGetter = extensionGetter;
        this.bufferSize = 200;
    }

    /**
     * Only for testing.
     *
     * @param bufferSize new buffer size for rebuilding indices
     */
    void setBufferSize(int bufferSize) {
        this.bufferSize = bufferSize;
    }

    /**
     * Only for testing.
     *
     * @param operationTimeout idle timeout for a single step or batch write
     */
    void setOperationTimeout(Duration operationTimeout) {
        this.operationTimeout = Objects.requireNonNull(operationTimeout);
    }

    /**
     * Only for testing.
     *
     * @param variantResolutionTimeout timeout for resolving variants of one source document
     */
    void setVariantResolutionTimeout(Duration variantResolutionTimeout) {
        this.variantResolutionTimeout = Objects.requireNonNull(variantResolutionTimeout);
    }

    /**
     * Only for testing.
     *
     * @param batchFlushInterval maximum interval before flushing buffered documents to the search engine
     */
    void setBatchFlushInterval(Duration batchFlushInterval) {
        this.batchFlushInterval = Objects.requireNonNull(batchFlushInterval);
    }

    @EventListener
    @Async
    void onApplicationEvent(HaloDocumentRebuildRequestEvent event) {
        boolean localizedOnly = event.isLocalizedOnly();
        runSerialized(cancelled -> getSearchEngine()
                .filter(searchEngine -> !localizedOnly || searchEngine.supportsLocalizedDocuments())
                .flatMap(searchEngine -> writeToEngine(cancelled, searchEngine::deleteAll)
                        .then(Mono.defer(() -> indexDocuments(
                                extensionGetter
                                        .getExtensions(HaloDocumentsProvider.class)
                                        .flatMap(HaloDocumentsProvider::fetchAll),
                                searchEngine,
                                cancelled)))));
    }

    @EventListener
    @Async
    void onApplicationEvent(HaloDocumentRefreshRequestEvent event) {
        if (event.getRefs().isEmpty()) {
            return;
        }
        runSerialized(cancelled -> getSearchEngine()
                .filter(searchEngine -> !event.isLocalizedOnly() || searchEngine.supportsLocalizedDocuments())
                .flatMap(searchEngine ->
                        indexDocuments(fetchDocumentsByRefs(event.getRefs()), searchEngine, cancelled)));
    }

    @EventListener
    @Async
    void onApplicationEvent(HaloDocumentAddRequestEvent event) {
        runSerialized(cancelled -> getSearchEngine().flatMap(searchEngine -> {
            if (!searchEngine.supportsLocalizedDocuments()) {
                return writeToEngine(cancelled, () -> searchEngine.addOrUpdate(event.getDocuments()));
            }
            return indexDocuments(Flux.fromIterable(event.getDocuments()), searchEngine, cancelled);
        }));
    }

    @EventListener
    @Async
    void onApplicationEvent(HaloDocumentDeleteRequestEvent event) {
        runSerialized(cancelled -> getSearchEngine()
                .flatMap(searchEngine ->
                        writeToEngine(cancelled, () -> searchEngine.deleteDocument(event.getDocIds()))));
    }

    private void runSerialized(Function<AtomicBoolean, Mono<Void>> operation) {
        try {
            indexLock.lockInterruptibly();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            log.warn("Interrupted while waiting for search index lock", e);
            return;
        }
        var cancelled = new AtomicBoolean(false);
        try {
            operation
                    .apply(cancelled)
                    .onErrorResume(TimeoutException.class, error -> {
                        log.warn("Search index operation timed out after {}", this.operationTimeout, error);
                        return Mono.empty();
                    })
                    .block();
        } finally {
            synchronized (writeMonitor) {
                cancelled.set(true);
            }
            indexLock.unlock();
        }
    }

    private Mono<Void> writeToEngine(AtomicBoolean cancelled, Runnable writeOperation) {
        return Mono.<Void>fromRunnable(() -> {
                    synchronized (writeMonitor) {
                        if (cancelled.get()) {
                            return;
                        }
                        writeOperation.run();
                    }
                })
                .subscribeOn(Schedulers.boundedElastic())
                .timeout(this.operationTimeout);
    }

    private Flux<HaloDocument> fetchDocumentsByRefs(Collection<Ref> resourceRefs) {
        return extensionGetter
                .getExtensions(HaloDocumentsProvider.class)
                .collectList()
                .flatMapMany(providers -> Flux.fromIterable(resourceRefs)
                        .concatMap(ref -> Flux.fromIterable(providers)
                                .concatMap(provider -> Mono.defer(() -> provider.fetchByRef(ref))
                                        .onErrorResume(error -> {
                                            log.warn(
                                                    "Failed to fetch search document for ref {} from provider {}",
                                                    ref,
                                                    provider.getType(),
                                                    error);
                                            return Mono.empty();
                                        }))));
    }

    private Mono<Void> indexDocuments(
            Flux<HaloDocument> documents, SearchEngine searchEngine, AtomicBoolean cancelled) {
        var consecutiveVariantFailures = new AtomicInteger(0);
        return documents
                .concatMap(document -> expand(document, searchEngine, consecutiveVariantFailures)
                        .collectList())
                .bufferTimeout(this.bufferSize, this.batchFlushInterval)
                .map(batch -> batch.stream().flatMap(List::stream).toList())
                .filter(batch -> !batch.isEmpty())
                .concatMap(batch -> writeToEngine(cancelled, () -> searchEngine.addOrUpdate(batch))
                        .thenReturn(batch.size()))
                .timeout(this.operationTimeout)
                .then();
    }

    private Flux<HaloDocument> expand(
            HaloDocument source, SearchEngine searchEngine, AtomicInteger consecutiveVariantFailures) {
        if (!searchEngine.supportsLocalizedDocuments()) {
            return Flux.just(source);
        }
        if (StringUtils.hasText(source.getLocale())) {
            return Flux.just(source);
        }
        if (consecutiveVariantFailures.get() >= MAX_CONSECUTIVE_VARIANT_FAILURES) {
            return Flux.just(source);
        }
        return extensionGetter
                .getEnabledExtension(HaloDocumentVariantProvider.class)
                .flatMapMany(provider -> provider.variants(source))
                .take(MAX_VARIANTS + 1L)
                .collectList()
                .timeout(this.variantResolutionTimeout)
                .map(variants -> expand(source, variants))
                .doOnNext(ignored -> consecutiveVariantFailures.set(0))
                .onErrorResume(error -> {
                    int failures = consecutiveVariantFailures.incrementAndGet();
                    if (failures == MAX_CONSECUTIVE_VARIANT_FAILURES) {
                        log.warn(
                                "Search variants failed {} consecutive times; indexing remaining source documents only",
                                failures,
                                error);
                    } else {
                        log.warn(
                                "Search variants unavailable for document {}; indexing source only",
                                source.getId(),
                                error);
                    }
                    return Mono.just(List.of(source));
                })
                .flatMapMany(Flux::fromIterable);
    }

    private static List<HaloDocument> expand(HaloDocument source, List<HaloDocumentVariantProvider.Variant> variants) {
        if (variants.size() > MAX_VARIANTS) {
            throw new IllegalArgumentException("Too many document variants");
        }
        var locales = new HashSet<String>();
        var documents = new ArrayList<HaloDocument>(variants.size() + 1);
        documents.add(source);
        for (var variant : variants) {
            String locale = new Locale.Builder()
                    .setLanguageTag(Objects.requireNonNull(variant.locale()))
                    .build()
                    .toLanguageTag();
            if (locale.equals("und")) {
                throw new IllegalArgumentException("Undetermined locale");
            }
            if (!locales.add(locale)) {
                throw new IllegalArgumentException("Duplicate locale");
            }
            var copy = new HaloDocument();
            BeanUtils.copyProperties(source, copy);
            copy.setId(source.getId() + ":locale:" + locale);
            copy.setSourceId(source.getId());
            copy.setLocale(locale);
            copy.setTitle(Objects.requireNonNull(variant.title()));
            copy.setDescription(variant.description());
            copy.setContent(Objects.requireNonNull(variant.content()));
            copy.setPermalink(Objects.requireNonNull(variant.permalink()));
            documents.add(copy);
        }
        return documents;
    }

    private Mono<SearchEngine> getSearchEngine() {
        return extensionGetter
                .getEnabledExtension(SearchEngine.class)
                .timeout(this.operationTimeout)
                .filter(SearchEngine::available)
                .doOnNext(searchEngine -> {
                    if (searchEngineUnavailable.compareAndSet(true, false)) {
                        log.info("Search engine is available again, resume handling search document events.");
                    }
                })
                .switchIfEmpty(Mono.fromRunnable(this::logSearchEngineUnavailable));
    }

    private void logSearchEngineUnavailable() {
        if (searchEngineUnavailable.compareAndSet(false, true)) {
            log.warn("Search engine is unavailable, skip handling search document events. "
                    + "The search index may be incomplete until the search engine is available.");
        }
    }
}
