package run.halo.app.extension;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;
import org.springframework.util.Assert;
import run.halo.app.extension.event.SchemeAddedEvent;
import run.halo.app.extension.event.SchemeRemovedEvent;
import run.halo.app.extension.index.IndexEngine;
import run.halo.app.extension.index.IndexSnapshotManager;
import run.halo.app.extension.index.IndexSpecs;
import run.halo.app.extension.index.ValueIndexSpec;
import run.halo.app.extension.storage.ExtensionStorageRegistry;

@Component
public class DefaultSchemeManager implements SchemeManager {

    private final List<Scheme> schemes;

    private final IndexEngine indexEngine;

    private final ObjectProvider<IndexSnapshotManager> snapshots;

    private final ApplicationEventPublisher eventPublisher;

    private final ExtensionStorageRegistry storageRegistry;

    public DefaultSchemeManager(
            IndexEngine indexEngine,
            ApplicationEventPublisher eventPublisher,
            ObjectProvider<IndexSnapshotManager> snapshots) {
        this(indexEngine, eventPublisher, snapshots, ExtensionStorageRegistry.empty());
    }

    @Autowired
    public DefaultSchemeManager(
            IndexEngine indexEngine,
            ApplicationEventPublisher eventPublisher,
            ObjectProvider<IndexSnapshotManager> snapshots,
            @Nullable ExtensionStorageRegistry storageRegistry) {
        this.snapshots = snapshots;
        this.indexEngine = indexEngine;
        this.eventPublisher = eventPublisher;
        this.storageRegistry = storageRegistry == null ? ExtensionStorageRegistry.empty() : storageRegistry;
        // we have to use CopyOnWriteArrayList at here to prevent concurrent modification between
        // registering and listing.
        schemes = new CopyOnWriteArrayList<>();
    }

    @Override
    public synchronized <E extends Extension> void register(Class<E> type, Consumer<IndexSpecs<E>> specsConsumer) {
        var scheme = Scheme.buildFromType(type);
        if (schemes.contains(scheme)) {
            return;
        }
        boolean usesInMemoryIndex = storageRegistry.usesInMemoryIndex(type);
        if (usesInMemoryIndex) {
            var indexSpecs = new DefaultIndexSpecs<E>();
            if (specsConsumer != null) {
                specsConsumer.accept(indexSpecs);
            }
            indexEngine.getIndicesManager().add(type, indexSpecs.getIndexSpecs());
        }
        schemes.add(scheme);
        try {
            eventPublisher.publishEvent(new SchemeAddedEvent(this, scheme));
        } catch (RuntimeException | Error failure) {
            // Failed or cancelled initialization must not make the next registration a no-op.
            schemes.remove(scheme);
            try {
                if (usesInMemoryIndex) {
                    indexEngine.getIndicesManager().remove(type);
                }
                eventPublisher.publishEvent(new SchemeRemovedEvent(this, scheme));
            } catch (RuntimeException | Error cleanupFailure) {
                if (cleanupFailure != failure) {
                    failure.addSuppressed(cleanupFailure);
                }
            }
            throw failure;
        }
    }

    @Override
    public synchronized void unregister(Scheme scheme) {
        if (schemes.contains(scheme)) {
            if (storageRegistry.usesInMemoryIndex(scheme.type())) {
                snapshots.getObject().unregister(scheme, () -> {
                    indexEngine.getIndicesManager().remove(scheme.type());
                    schemes.remove(scheme);
                });
            } else {
                schemes.remove(scheme);
            }
            eventPublisher.publishEvent(new SchemeRemovedEvent(this, scheme));
        }
    }

    @Override
    public List<Scheme> schemes() {
        return Collections.unmodifiableList(schemes);
    }

    private static class DefaultIndexSpecs<E extends Extension> implements IndexSpecs<E> {

        private final Map<String, ValueIndexSpec<E, ?>> specMap;

        private DefaultIndexSpecs() {
            this.specMap = new HashMap<>();
        }

        @Override
        public <K extends Comparable<K>> void add(ValueIndexSpec<E, K> indexSpec) {
            Assert.isTrue(
                    !specMap.containsKey(indexSpec.getName()),
                    "Index spec with name " + indexSpec.getName() + " already exists.");
            this.specMap.put(indexSpec.getName(), indexSpec);
        }

        @Override
        public List<ValueIndexSpec<E, ?>> getIndexSpecs() {
            return specMap.values().stream().toList();
        }
    }
}
