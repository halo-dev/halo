package run.halo.app.extension.gc;

import java.time.Duration;
import java.time.Instant;
import java.util.function.Predicate;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;
import reactor.core.publisher.Mono;
import run.halo.app.extension.Extension;
import run.halo.app.extension.ExtensionClient;
import run.halo.app.extension.SchemeManager;
import run.halo.app.extension.controller.*;
import run.halo.app.extension.event.SchemeAddedEvent;
import run.halo.app.extension.storage.ExtensionRecordStore;

@Slf4j
@Component
class GcReconciler implements Reconciler<GcRequest> {

    private final ExtensionClient client;

    private final SchemeManager schemeManager;

    private final RequestQueue<GcRequest> queue;

    private final GcSynchronizer synchronizer;

    private final ExtensionRecordStore recordStore;

    GcReconciler(ExtensionClient client, SchemeManager schemeManager, ExtensionRecordStore recordStore) {
        this.client = client;
        this.recordStore = recordStore;
        this.queue = new DefaultQueue<>(Instant::now, Duration.ofMillis(500));
        this.synchronizer = new GcSynchronizer(client, queue, schemeManager);
        this.schemeManager = schemeManager;
    }

    @Override
    public Result reconcile(GcRequest request) {
        log.debug("Extension {} is being deleted", request);
        var scheme = schemeManager.get(request.gvk());
        client.fetch(scheme.type(), request.name())
                .filter(deletable())
                .ifPresent(extension -> doDelete(extension).blockOptional(Duration.ofSeconds(30)));
        return null;
    }

    private <E extends Extension> Mono<Void> doDelete(E extension) {
        return recordStore
                .hardDelete(extension)
                .doOnSuccess(ignored -> log.info(
                        "Extension {}/{} was deleted",
                        extension.groupVersionKind(),
                        extension.getMetadata().getName()));
    }

    @Override
    public Controller setupWith(ControllerBuilder builder) {
        return new DefaultController<>(
                "garbage-collector-controller",
                this,
                queue,
                synchronizer,
                Duration.ofMillis(500),
                Duration.ofSeconds(1000),
                // TODO Make it configurable
                10);
    }

    @EventListener
    void onSchemeAddedEvent(SchemeAddedEvent event) {
        synchronizer.onApplicationEvent(event);
    }

    private Predicate<Extension> deletable() {
        return extension -> CollectionUtils.isEmpty(extension.getMetadata().getFinalizers())
                && extension.getMetadata().getDeletionTimestamp() != null;
    }
}
