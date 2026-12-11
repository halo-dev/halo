package run.halo.app.search;

import java.time.Duration;
import java.util.concurrent.atomic.AtomicBoolean;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import run.halo.app.plugin.extensionpoint.ExtensionGetter;
import run.halo.app.search.event.HaloDocumentAddRequestEvent;
import run.halo.app.search.event.HaloDocumentDeleteRequestEvent;
import run.halo.app.search.event.HaloDocumentRebuildRequestEvent;

@Slf4j
@Component
public class HaloDocumentEventsListener {

    private final ExtensionGetter extensionGetter;

    private final AtomicBoolean searchEngineUnavailable = new AtomicBoolean(false);

    private int bufferSize;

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

    @EventListener
    @Async
    void onApplicationEvent(HaloDocumentRebuildRequestEvent event) {
        getSearchEngine()
                .doOnNext(SearchEngine::deleteAll)
                .flatMap(searchEngine -> extensionGetter
                        .getExtensions(HaloDocumentsProvider.class)
                        .flatMap(HaloDocumentsProvider::fetchAll)
                        .buffer(this.bufferSize)
                        .doOnNext(searchEngine::addOrUpdate)
                        .then())
                .blockOptional(Duration.ofMinutes(1));
    }

    @EventListener
    @Async
    void onApplicationEvent(HaloDocumentAddRequestEvent event) {
        getSearchEngine()
                .doOnNext(searchEngine -> searchEngine.addOrUpdate(event.getDocuments()))
                .then()
                .blockOptional(Duration.ofMinutes(1));
    }

    @EventListener
    @Async
    void onApplicationEvent(HaloDocumentDeleteRequestEvent event) {
        getSearchEngine()
                .doOnNext(searchEngine -> searchEngine.deleteDocument(event.getDocIds()))
                .then()
                .blockOptional(Duration.ofMinutes(1));
    }

    private Mono<SearchEngine> getSearchEngine() {
        return extensionGetter
                .getEnabledExtension(SearchEngine.class)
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
