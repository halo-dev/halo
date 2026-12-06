package run.halo.app.extension.storage;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import run.halo.app.extension.Extension;
import run.halo.app.extension.ExtensionStoreUtil;
import run.halo.app.extension.GroupVersionKind;
import run.halo.app.extension.Scheme;

/**
 * Registry that routes {@link Extension} types, {@link GroupVersionKind}s, and legacy store prefixes to their dedicated
 * {@link ExtensionStorage} backends.
 */
@Component
public class ExtensionStorageRegistry {

    private final Map<Class<? extends Extension>, ExtensionStorage<?>> byType;

    private final Map<GroupVersionKind, ExtensionStorage<?>> byGvk;

    private final Map<String, ExtensionStorage<?>> byStorePrefix;

    private final List<ExtensionStorage<?>> relationalStorages;

    @Autowired
    public ExtensionStorageRegistry(ObjectProvider<ExtensionStorage<?>> storageProvider) {
        this(storageProvider.orderedStream().toList());
    }

    public ExtensionStorageRegistry(Collection<? extends ExtensionStorage<?>> storages) {
        var typeMap = new LinkedHashMap<Class<? extends Extension>, ExtensionStorage<?>>();
        var gvkMap = new LinkedHashMap<GroupVersionKind, ExtensionStorage<?>>();
        var prefixMap = new LinkedHashMap<String, ExtensionStorage<?>>();

        for (var storage : storages) {
            var type = storage.extensionType();
            var gvk = GroupVersionKind.fromExtension(type);
            var scheme = Scheme.buildFromType(type);
            var prefix = ExtensionStoreUtil.buildStoreNamePrefix(scheme) + "/";

            if (typeMap.putIfAbsent(type, storage) != null) {
                throw new IllegalStateException("Duplicate ExtensionStorage registered for type: " + type.getName());
            }
            gvkMap.put(gvk, storage);
            prefixMap.put(prefix, storage);
        }

        this.byType = Collections.unmodifiableMap(typeMap);
        this.byGvk = Collections.unmodifiableMap(gvkMap);
        this.byStorePrefix = Collections.unmodifiableMap(prefixMap);
        this.relationalStorages = storages.stream()
                .filter(storage -> !storage.usesInMemoryIndex())
                .<ExtensionStorage<?>>map(s -> s)
                .toList();
    }

    public static ExtensionStorageRegistry empty() {
        return new ExtensionStorageRegistry(List.of());
    }

    @SuppressWarnings("unchecked")
    public <E extends Extension> Optional<ExtensionStorage<E>> find(Class<E> type) {
        return Optional.ofNullable((ExtensionStorage<E>) byType.get(type));
    }

    public Optional<ExtensionStorage<?>> find(GroupVersionKind gvk) {
        return Optional.ofNullable(byGvk.get(gvk));
    }

    /**
     * Resolves a storage backend from a legacy {@code extensions.name} key such as
     * {@code /registry/security.halo.run/remembermetokens/my-token}.
     */
    public Optional<ExtensionStorage<?>> findByStoreName(String storeName) {
        for (var entry : byStorePrefix.entrySet()) {
            if (storeName.startsWith(entry.getKey())) {
                return Optional.of(entry.getValue());
            }
        }
        return Optional.empty();
    }

    /** Returns {@code false} when the type is backed by a dedicated SQL storage without in-memory indices. */
    public boolean usesInMemoryIndex(Class<? extends Extension> type) {
        var storage = byType.get(type);
        return storage == null || storage.usesInMemoryIndex();
    }

    public List<ExtensionStorage<?>> getRelationalStorages() {
        return relationalStorages;
    }
}
