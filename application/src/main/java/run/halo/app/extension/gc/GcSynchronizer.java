package run.halo.app.extension.gc;

import static run.halo.app.extension.index.query.Queries.greaterThan;
import static run.halo.app.extension.index.query.Queries.isNull;
import static run.halo.app.extension.index.query.Queries.not;

import java.util.List;
import org.springframework.context.ApplicationListener;
import org.springframework.data.domain.Sort;
import run.halo.app.extension.*;
import run.halo.app.extension.controller.RequestQueue;
import run.halo.app.extension.controller.Synchronizer;
import run.halo.app.extension.event.SchemeAddedEvent;
import run.halo.app.extension.router.selector.FieldSelector;

class GcSynchronizer implements Synchronizer<GcRequest>, ApplicationListener<SchemeAddedEvent> {

    private static final int DEFAULT_BATCH_SIZE = 1000;

    private final ExtensionClient client;

    private final RequestQueue<GcRequest> queue;

    private final SchemeManager schemeManager;

    private boolean disposed = false;

    private boolean started = false;

    private final Watcher watcher;

    GcSynchronizer(ExtensionClient client, RequestQueue<GcRequest> queue, SchemeManager schemeManager) {
        this.client = client;
        this.queue = queue;
        this.schemeManager = schemeManager;
        this.watcher = new GcWatcher(queue);
    }

    @Override
    public void dispose() {
        if (isDisposed()) {
            return;
        }
        this.disposed = true;
        this.watcher.dispose();
    }

    @Override
    public boolean isDisposed() {
        return disposed;
    }

    @Override
    public void onApplicationEvent(SchemeAddedEvent event) {
        if (started) {
            listDeleted(event.getScheme());
        }
    }

    @Override
    public void start() {
        if (isDisposed() || started) {
            return;
        }
        this.started = true;
        client.watch(watcher);
        schemeManager.schemes().forEach(this::listDeleted);
    }

    private void listDeleted(Scheme scheme) {
        var options = new ListOptions().setFieldSelector(FieldSelector.of(not(isNull("metadata.deletionTimestamp"))));
        var sort = Sort.by(Sort.Order.asc("metadata.name"));
        var names = client.listTopNames(scheme.type(), options, sort, DEFAULT_BATCH_SIZE);
        enqueue(scheme.groupVersionKind(), names);
        while (names.size() == DEFAULT_BATCH_SIZE) {
            var lastName = names.getLast();
            var nextOptions = ListOptions.builder(options)
                    .andQuery(greaterThan("metadata.name", lastName))
                    .build();
            names = client.listTopNames(scheme.type(), nextOptions, sort, DEFAULT_BATCH_SIZE);
            enqueue(scheme.groupVersionKind(), names);
        }
    }

    private void enqueue(GroupVersionKind gvk, List<String> names) {
        names.forEach(name -> queue.addImmediately(new GcRequest(gvk, name)));
    }
}
