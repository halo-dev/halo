package run.halo.app.extension.storage;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.ReactiveTransactionManager;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import run.halo.app.extension.Extension;
import run.halo.app.extension.ExtensionConverter;
import run.halo.app.extension.index.IndexEngine;
import run.halo.app.extension.index.IndexSnapshotWriteBarrier;
import run.halo.app.extension.store.ExtensionStore;
import run.halo.app.extension.store.ExtensionStoreRepository;
import run.halo.app.extension.store.ReactiveExtensionStoreClient;

@Component
public class DefaultExtensionRecordStore implements ExtensionRecordStore {

    private final ExtensionStoreRepository repository;

    private final R2dbcEntityTemplate entityTemplate;

    private final ReactiveExtensionStoreClient storeClient;

    private final ExtensionConverter converter;

    private final IndexEngine indexEngine;

    private final ReactiveTransactionManager transactionManager;

    private final ExtensionStorageRegistry storageRegistry;

    private final Scheduler scheduler = Schedulers.boundedElastic();

    public DefaultExtensionRecordStore(
            ExtensionStoreRepository repository,
            R2dbcEntityTemplate entityTemplate,
            ReactiveExtensionStoreClient storeClient,
            ExtensionConverter converter,
            IndexEngine indexEngine,
            ReactiveTransactionManager transactionManager,
            ExtensionStorageRegistry storageRegistry) {
        this.repository = repository;
        this.entityTemplate = entityTemplate;
        this.storeClient = storeClient;
        this.converter = converter;
        this.indexEngine = indexEngine;
        this.transactionManager = transactionManager;
        this.storageRegistry = storageRegistry;
    }

    @Override
    public Mono<Void> hardDelete(Extension extension) {
        var metadata = extension.getMetadata();
        var storage = storageRegistry.find(extension.groupVersionKind());
        if (storage.isPresent()) {
            return storage.get().hardDelete(metadata.getName(), metadata.getVersion());
        }

        var extensionStore = converter.convertTo(extension);
        var tx = TransactionalOperator.create(transactionManager);
        return storeClient
                .delete(extensionStore.getName(), extensionStore.getVersion())
                .flatMap(deleted -> Mono.fromRunnable(() -> indexEngine.delete(List.of(extension)))
                        .subscribeOn(this.scheduler))
                .as(tx::transactional)
                .contextWrite(context -> context.put(IndexSnapshotWriteBarrier.INDEXED_WRITE, true))
                .then();
    }

    @Override
    public Flux<ExtensionStore> exportAll(int fetchSize) {
        Flux<ExtensionStore> legacyStores = entityTemplate
                .select(ExtensionStore.class)
                .withFetchSize(fetchSize)
                .all();
        var relationalStorages = storageRegistry.getRelationalStorages();
        if (relationalStorages.isEmpty()) {
            return legacyStores;
        }
        Flux<ExtensionStore> relationalStores = Flux.fromIterable(relationalStorages)
                .concatMap(storage -> storage.exportAll().map(converter::convertTo));
        return Flux.concat(legacyStores, relationalStores);
    }

    @Override
    public Mono<Void> truncateAll() {
        return repository
                .deleteAll()
                .then(Flux.fromIterable(storageRegistry.getRelationalStorages())
                        .concatMap(ExtensionStorage::truncateAll)
                        .then());
    }

    @Override
    public Mono<Void> importBatch(List<ExtensionStore> stores) {
        if (stores.isEmpty()) {
            return Mono.empty();
        }
        var legacyBatch = new ArrayList<ExtensionStore>();
        var relationalBatches = new LinkedHashMap<ExtensionStorage<?>, List<ExtensionStore>>();
        for (var store : stores) {
            var storageOpt = storageRegistry.findByStoreName(store.getName());
            if (storageOpt.isPresent()) {
                relationalBatches
                        .computeIfAbsent(storageOpt.get(), ignored -> new ArrayList<>())
                        .add(store);
            } else {
                legacyBatch.add(store);
            }
        }

        Mono<Void> legacyRestore = legacyBatch.isEmpty()
                ? Mono.empty()
                : repository.saveAll(legacyBatch).then();
        Mono<Void> relationalRestore = Flux.fromIterable(relationalBatches.entrySet())
                .concatMap(entry -> importRelationalBatch(entry.getKey(), entry.getValue()))
                .then();
        return legacyRestore.then(relationalRestore);
    }

    private <E extends Extension> Mono<Void> importRelationalBatch(
            ExtensionStorage<E> storage, List<ExtensionStore> stores) {
        var entities = stores.stream()
                .map(store -> converter.convertFrom(storage.extensionType(), store))
                .toList();
        return storage.importBatch(entities);
    }
}
