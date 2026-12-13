package run.halo.app.extension;

import static org.apache.commons.lang3.RandomStringUtils.secure;
import static org.springframework.util.StringUtils.hasText;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.function.Predicate;
import java.util.stream.StreamSupport;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.data.util.Predicates;
import org.springframework.stereotype.Component;
import org.springframework.transaction.ReactiveTransactionManager;
import org.springframework.transaction.reactive.TransactionalOperator;
import org.springframework.util.Assert;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import reactor.util.retry.Retry;
import run.halo.app.extension.exception.ExtensionNotFoundException;
import run.halo.app.extension.index.IndexEngine;
import run.halo.app.extension.index.IndexSnapshotWriteBarrier;
import run.halo.app.extension.index.IndexedQueryEngine;
import run.halo.app.extension.storage.ExtensionStorage;
import run.halo.app.extension.storage.ExtensionStorageRegistry;
import run.halo.app.extension.store.ReactiveExtensionStoreClient;
import run.halo.app.infra.exception.DuplicateNameException;

@Slf4j
@Component
public class ReactiveExtensionClientImpl implements ReactiveExtensionClient, DisposableBean {

    public static final int GENERATE_NAME_RANDOM_LENGTH = 8;

    private static final int LIST_ALL_BATCH_SIZE = 1000;

    private final ReactiveExtensionStoreClient client;

    private final ExtensionConverter converter;

    private final SchemeManager schemeManager;

    private final Watcher.WatcherComposite watchers = new Watcher.WatcherComposite();

    private final ObjectMapper objectMapper;

    private final IndexEngine indexEngine;

    private final ExtensionStorageRegistry storageRegistry;

    private Scheduler scheduler;

    // Keep index query computation isolated from the shared boundedElastic pool. Callers may
    // block on boundedElastic while waiting for a query, so scheduling the query on the same
    // pool can starve it and cause a timeout.
    private Scheduler queryScheduler;

    private TransactionalOperator transactionalOperator;

    public ReactiveExtensionClientImpl(
            ReactiveExtensionStoreClient client,
            ExtensionConverter converter,
            SchemeManager schemeManager,
            ObjectMapper objectMapper,
            IndexEngine indexEngine,
            ReactiveTransactionManager reactiveTransactionManager) {
        this(
                client,
                converter,
                schemeManager,
                objectMapper,
                indexEngine,
                reactiveTransactionManager,
                ExtensionStorageRegistry.empty());
    }

    @Autowired
    public ReactiveExtensionClientImpl(
            ReactiveExtensionStoreClient client,
            ExtensionConverter converter,
            SchemeManager schemeManager,
            ObjectMapper objectMapper,
            IndexEngine indexEngine,
            ReactiveTransactionManager reactiveTransactionManager,
            @Nullable ExtensionStorageRegistry storageRegistry) {
        this.client = client;
        this.converter = converter;
        this.schemeManager = schemeManager;
        this.objectMapper = objectMapper;
        this.indexEngine = indexEngine;
        this.storageRegistry = storageRegistry == null ? ExtensionStorageRegistry.empty() : storageRegistry;
        this.transactionalOperator = TransactionalOperator.create(reactiveTransactionManager);
        this.scheduler = Schedulers.boundedElastic();
        this.queryScheduler = Schedulers.newBoundedElastic(
                Math.max(2, Runtime.getRuntime().availableProcessors()),
                Schedulers.DEFAULT_BOUNDED_ELASTIC_QUEUESIZE,
                "extension-query");
    }

    @Override
    public void destroy() {
        this.queryScheduler.dispose();
    }

    /**
     * Only for test.
     *
     * @param scheduler the scheduler to set
     */
    void setScheduler(Scheduler scheduler) {
        this.scheduler = scheduler;
    }

    /**
     * Only for test.
     *
     * @param scheduler the scheduler to set
     */
    void setQueryScheduler(Scheduler scheduler) {
        this.queryScheduler = scheduler;
    }

    /** Only for test. */
    void setTransactionalOperator(TransactionalOperator transactionalOperator) {
        this.transactionalOperator = transactionalOperator;
    }

    @Override
    public <E extends Extension> Flux<E> list(Class<E> type, Predicate<E> predicate, Comparator<E> comparator) {
        var scheme = schemeManager.get(type);
        var storage = storageRegistry.find(type);
        if (storage.isPresent()) {
            return storage.get().list(predicate, comparator);
        }
        var prefix = ExtensionStoreUtil.buildStoreNamePrefix(scheme);

        return client.listByNamePrefix(prefix)
                .map(extensionStore -> converter.convertFrom(type, extensionStore))
                .filter(predicate == null ? Predicates.isTrue() : predicate)
                .sort(comparator == null ? Comparator.naturalOrder() : comparator);
    }

    @Override
    public <E extends Extension> Mono<ListResult<E>> list(
            Class<E> type, Predicate<E> predicate, Comparator<E> comparator, int page, int size) {
        var extensions = list(type, predicate, comparator);
        var totalMono = extensions.count();
        if (page > 0) {
            extensions = extensions.skip(((long) (page - 1)) * (long) size);
        }
        if (size > 0) {
            extensions = extensions.take(size);
        }
        return extensions.collectList().zipWith(totalMono).map(tuple -> {
            List<E> content = tuple.getT1();
            Long total = tuple.getT2();
            return new ListResult<>(page, size, total, content);
        });
    }

    @Override
    public <E extends Extension> Flux<E> listAll(Class<E> type, ListOptions options, Sort sort) {
        var nullSafeSort = Optional.ofNullable(sort).orElseGet(() -> {
            log.warn("The sort parameter is null, it is recommended to use Sort.unsorted() "
                    + "instead and the compatibility support for null will be removed in the "
                    + "subsequent version.");
            return Sort.unsorted();
        });
        var scheme = schemeManager.get(type);
        var storage = storageRegistry.find(type);
        if (storage.isPresent()) {
            return storage.get().listAll(options, nullSafeSort);
        }

        return Mono.fromCallable(() -> indexEngine.retrieveAll(scheme.type(), options, nullSafeSort))
                .subscribeOn(this.queryScheduler)
                .flatMapMany(objectKeys -> {
                    var storeNames = StreamSupport.stream(objectKeys.spliterator(), false)
                            .map(objectKey -> ExtensionStoreUtil.buildStoreName(scheme, objectKey))
                            .toList();
                    if (log.isDebugEnabled()) {
                        if (storeNames.size() > 500) {
                            log.warn("""
                                The number of objects retrieved by listAll is too large ({}) \
                                and it is recommended to use paging query.\
                                """, storeNames.size());
                        }
                    }
                    long startTimeMs = System.currentTimeMillis();
                    return Flux.fromIterable(storeNames)
                            .buffer(LIST_ALL_BATCH_SIZE)
                            .concatMap(batch -> client.listByNames(batch)
                                    .map(extensionStore -> converter.convertFrom(type, extensionStore)))
                            .doOnComplete(() -> log.debug(
                                    "Successfully retrieved all by names from db for {} in {}ms",
                                    scheme.groupVersionKind(),
                                    System.currentTimeMillis() - startTimeMs));
                });
    }

    @Override
    public <E extends Extension> Flux<String> listAllNames(Class<E> type, ListOptions options, Sort sort) {
        var scheme = schemeManager.get(type);
        var storage = storageRegistry.find(type);
        if (storage.isPresent()) {
            return storage.get().listAllNames(options, sort);
        }
        return Mono.fromCallable(() -> indexEngine.retrieveAll(scheme.type(), options, sort))
                .subscribeOn(this.queryScheduler)
                .flatMapMany(Flux::fromIterable);
    }

    @Override
    public <E extends Extension> Flux<String> listTopNames(Class<E> type, ListOptions options, Sort sort, int topN) {
        var scheme = schemeManager.get(type);
        var storage = storageRegistry.find(type);
        if (storage.isPresent()) {
            return storage.get().listTopNames(options, sort, topN);
        }
        return Mono.fromCallable(() -> indexEngine.retrieveTopN(scheme.type(), options, sort, topN))
                .subscribeOn(this.queryScheduler)
                .flatMapMany(Flux::fromIterable);
    }

    @Override
    public <E extends Extension> Mono<ListResult<E>> listBy(Class<E> type, ListOptions options, PageRequest page) {
        var scheme = schemeManager.get(type);
        var storage = storageRegistry.find(type);
        if (storage.isPresent()) {
            return storage.get().listBy(options, page);
        }
        return Mono.fromCallable(() -> indexEngine.retrieve(scheme.type(), options, page))
                .subscribeOn(this.queryScheduler)
                .flatMap(listResult -> {
                    var storeNames = listResult
                            .get()
                            .map(objectKey -> ExtensionStoreUtil.buildStoreName(scheme, objectKey))
                            .toList();
                    final long startTimeMs = System.currentTimeMillis();
                    return client.listByNames(storeNames)
                            .map(extensionStore -> converter.convertFrom(type, extensionStore))
                            .doOnComplete(() -> log.debug(
                                    "Successfully retrieved by names from db for {} in {}ms",
                                    scheme.groupVersionKind(),
                                    System.currentTimeMillis() - startTimeMs))
                            .collectList()
                            .map(items -> new ListResult<>(
                                    page.getPageNumber(), page.getPageSize(), listResult.getTotal(), items));
                })
                .defaultIfEmpty(ListResult.emptyResult());
    }

    @Override
    public <E extends Extension> Mono<ListResult<String>> listNamesBy(
            Class<E> type, ListOptions options, PageRequest pageable) {
        var scheme = schemeManager.get(type);
        var storage = storageRegistry.find(type);
        if (storage.isPresent()) {
            return storage.get().listNamesBy(options, pageable);
        }
        return Mono.fromCallable(() -> indexEngine.retrieve(scheme.type(), options, pageable))
                .subscribeOn(this.queryScheduler);
    }

    @Override
    public <E extends Extension> Mono<Long> countBy(Class<E> type, ListOptions options) {
        var scheme = schemeManager.get(type);
        var storage = storageRegistry.find(type);
        if (storage.isPresent()) {
            return storage.get().countBy(options);
        }
        return Mono.fromCallable(() -> indexEngine.count(scheme.type(), options))
                .subscribeOn(this.queryScheduler);
    }

    @Override
    public <E extends Extension> Mono<E> fetch(Class<E> type, String name) {
        var scheme = schemeManager.get(type);
        var storage = storageRegistry.find(type);
        if (storage.isPresent()) {
            return storage.get().fetch(name);
        }
        var storeName = ExtensionStoreUtil.buildStoreName(scheme, name);
        return client.fetchByName(storeName).map(extensionStore -> converter.convertFrom(type, extensionStore));
    }

    @Override
    public Mono<Unstructured> fetch(GroupVersionKind gvk, String name) {
        var scheme = schemeManager.get(gvk);
        var storage = storageRegistry.find(gvk);
        if (storage.isPresent()) {
            return storage.get().fetch(name).map(this::convertToUnstructured);
        }
        var storeName = ExtensionStoreUtil.buildStoreName(scheme, name);
        return client.fetchByName(storeName)
                .map(extensionStore -> converter.convertFrom(Unstructured.class, extensionStore));
    }

    private Mono<JsonExtension> fetchJsonExtension(GroupVersionKind gvk, String name) {
        var scheme = schemeManager.get(gvk);
        var storage = storageRegistry.find(gvk);
        if (storage.isPresent()) {
            return storage.get().fetch(name).map(ext -> new JsonExtension(objectMapper, ext));
        }
        var storeName = ExtensionStoreUtil.buildStoreName(scheme, name);
        return client.fetchByName(storeName)
                .map(extensionStore -> converter.convertFrom(JsonExtension.class, extensionStore));
    }

    @Override
    public <E extends Extension> Mono<E> get(Class<E> type, String name) {
        return fetch(type, name).switchIfEmpty(Mono.error(() -> {
            var gvk = GroupVersionKind.fromExtension(type);
            return new ExtensionNotFoundException(gvk, name);
        }));
    }

    private Mono<Unstructured> get(GroupVersionKind gvk, String name) {
        return fetch(gvk, name).switchIfEmpty(Mono.error(() -> new ExtensionNotFoundException(gvk, name)));
    }

    @Override
    public Mono<JsonExtension> getJsonExtension(GroupVersionKind gvk, String name) {
        return fetchJsonExtension(gvk, name).switchIfEmpty(Mono.error(() -> new ExtensionNotFoundException(gvk, name)));
    }

    @Override
    public <E extends Extension> Mono<E> create(E extension) {
        var storage = storageRegistry.find(extension.groupVersionKind());
        if (storage.isPresent()) {
            return createWithStorage(storage.get(), extension);
        }
        return Mono.fromCallable(() -> {
                    var metadata = extension.getMetadata();
                    // those fields should be managed by halo.
                    metadata.setCreationTimestamp(Instant.now());
                    metadata.setDeletionTimestamp(null);
                    metadata.setVersion(null);

                    if (!hasText(metadata.getName())) {
                        if (!hasText(metadata.getGenerateName())) {
                            throw new IllegalArgumentException(
                                    "The metadata.generateName must not be blank when metadata.name is " + "blank");
                        }

                        // generate name with random text
                        metadata.setName(metadata.getGenerateName()
                                + secure().nextAlphanumeric(GENERATE_NAME_RANDOM_LENGTH)
                                        // Prevent data conflicts caused by database case sensitivity
                                        .toLowerCase());
                    }
                    extension.setMetadata(metadata);
                    return converter.convertTo(extension);
                })
                .subscribeOn(this.scheduler)
                // the method secureStrong() may invoke blocking SecureRandom, so we need to subscribe
                // on boundedElastic thread pool.
                .flatMap(extStore -> doCreate(extension, extStore.getName(), extStore.getData()))
                .flatMap(created -> Mono.fromCallable(() -> {
                            watchers.onAdd(convertToRealExtension(created));
                            return created;
                        })
                        .subscribeOn(this.scheduler))
                .retryWhen(Retry.backoff(3, Duration.ofMillis(100))
                        // retry when generateName is set
                        .filter(t -> t instanceof DataIntegrityViolationException
                                && hasText(extension.getMetadata().getGenerateName())));
    }

    @Override
    public <E extends Extension> Mono<E> update(E extension) {
        var storage = storageRegistry.find(extension.groupVersionKind());
        if (storage.isPresent()) {
            return updateWithStorage(storage.get(), extension);
        }
        // Refactor the atomic reference if we have a better solution.
        return getLatest(extension).flatMap(old -> {
            var oldJsonExt = new JsonExtension(objectMapper, old);
            var newJsonExt = new JsonExtension(objectMapper, extension);
            // reset some mandatory fields
            var oldMetadata = oldJsonExt.getMetadata();
            var newMetadata = newJsonExt.getMetadata();
            newMetadata.setCreationTimestamp(oldMetadata.getCreationTimestamp());
            newMetadata.setGenerateName(oldMetadata.getGenerateName());

            // If the extension is an unstructured, the version type may be integer instead of long.
            // reset metadata.version for long type.
            oldMetadata.setVersion(oldMetadata.getVersion());
            newMetadata.setVersion(newMetadata.getVersion());

            if (Objects.equals(oldJsonExt, newJsonExt)) {
                // skip updating if not data changed.
                return Mono.just(extension);
            }

            var onlyStatusChanged = isOnlyStatusChanged(oldJsonExt.getInternal(), newJsonExt.getInternal());

            var store = this.converter.convertTo(newJsonExt);
            var doUpdate = doUpdate(extension, store.getName(), store.getVersion(), store.getData());
            if (!onlyStatusChanged) {
                doUpdate = doUpdate.flatMap(updated -> Mono.fromCallable(() -> {
                            watchers.onUpdate(convertToRealExtension(old), convertToRealExtension(updated));
                            return updated;
                        })
                        .subscribeOn(this.scheduler));
            }
            return doUpdate;
        });
    }

    private Mono<? extends Extension> getLatest(Extension extension) {
        if (extension instanceof Unstructured) {
            return get(extension.groupVersionKind(), extension.getMetadata().getName());
        }
        if (extension instanceof JsonExtension) {
            return getJsonExtension(
                    extension.groupVersionKind(), extension.getMetadata().getName());
        }
        return get(extension.getClass(), extension.getMetadata().getName());
    }

    @Override
    public <E extends Extension> Mono<E> delete(E extension) {
        // make sure the version is not null, or it will cause extension insertion.
        Assert.notNull(extension.getMetadata().getVersion(), "Extension version must not be null");
        var storage = storageRegistry.find(extension.groupVersionKind());
        if (storage.isPresent()) {
            return deleteWithStorage(storage.get(), extension);
        }
        // set deletionTimestamp
        extension.getMetadata().setDeletionTimestamp(Instant.now());
        var es = converter.convertTo(extension);
        return doUpdate(extension, es.getName(), es.getVersion(), es.getData())
                .flatMap(deleted -> Mono.fromCallable(() -> {
                            watchers.onDelete(convertToRealExtension(extension));
                            return deleted;
                        })
                        .subscribeOn(this.scheduler));
    }

    @Override
    public IndexedQueryEngine indexedQueryEngine() {
        return new IndexedQueryEngine() {
            @Override
            public ListResult<String> retrieve(GroupVersionKind gvk, ListOptions options, PageRequest page) {
                var scheme = schemeManager.get(gvk);
                var storage = storageRegistry.find(gvk);
                if (storage.isPresent()) {
                    return storage.get().listNamesBy(options, page).block();
                }
                return indexEngine.retrieve(scheme.type(), options, page);
            }

            @Override
            public List<String> retrieveAll(GroupVersionKind gvk, ListOptions options, Sort sort) {
                var scheme = schemeManager.get(gvk);
                var storage = storageRegistry.find(gvk);
                if (storage.isPresent()) {
                    return storage.get()
                            .listAllNames(options, sort)
                            .collectList()
                            .block();
                }
                return StreamSupport.stream(
                                indexEngine
                                        .retrieveAll(scheme.type(), options, sort)
                                        .spliterator(),
                                false)
                        .toList();
            }
        };
    }

    @SuppressWarnings("unchecked")
    private <E extends Extension, R extends Extension> Mono<E> createWithStorage(
            ExtensionStorage<R> storage, E extension) {
        final boolean generateNewName = !hasText(extension.getMetadata().getName());
        return Mono.fromCallable(() -> {
                    // Ensure scheme is still registered.
                    schemeManager.get(extension.groupVersionKind());
                    var metadata = extension.getMetadata();
                    metadata.setCreationTimestamp(Instant.now());
                    metadata.setDeletionTimestamp(null);
                    metadata.setVersion(null);
                    if (generateNewName) {
                        if (!hasText(metadata.getGenerateName())) {
                            throw new IllegalArgumentException(
                                    "The metadata.generateName must not be blank when metadata.name is blank");
                        }
                        metadata.setName(metadata.getGenerateName()
                                + secure().nextAlphanumeric(GENERATE_NAME_RANDOM_LENGTH)
                                        .toLowerCase());
                    }
                    extension.setMetadata(metadata);
                    if (extension instanceof Unstructured || extension instanceof JsonExtension) {
                        // Validate untrusted dynamic payloads against OpenAPI schema.
                        converter.convertTo(extension);
                    }
                    return (R) convertToRealExtension(extension);
                })
                .subscribeOn(this.scheduler)
                .flatMap(storage::create)
                .flatMap(created -> Mono.fromCallable(() -> {
                            watchers.onAdd(created);
                            return adaptReturnType(extension, created);
                        })
                        .subscribeOn(this.scheduler))
                .retryWhen(Retry.backoff(3, Duration.ofMillis(100))
                        .filter(t ->
                                (t instanceof DataIntegrityViolationException || t instanceof DuplicateNameException)
                                        && generateNewName
                                        && hasText(extension.getMetadata().getGenerateName())));
    }

    @SuppressWarnings("unchecked")
    private <E extends Extension, R extends Extension> Mono<E> updateWithStorage(
            ExtensionStorage<R> storage, E extension) {
        var gvk = extension.groupVersionKind();
        schemeManager.get(gvk);
        var name = extension.getMetadata().getName();
        return storage.fetch(name)
                .switchIfEmpty(Mono.error(() -> new ExtensionNotFoundException(gvk, name)))
                .flatMap(old -> {
                    var newReal = (R) convertToRealExtension(extension);
                    var oldMetadata = old.getMetadata();
                    var newMetadata = newReal.getMetadata();
                    newMetadata.setCreationTimestamp(oldMetadata.getCreationTimestamp());
                    newMetadata.setGenerateName(oldMetadata.getGenerateName());

                    // Metadata.equals excludes version, so a stale writer with the same document must
                    // still hit the optimistic lock instead of being reported as a successful no-op.
                    if (storage.isUnchanged(old, newReal)
                            && Objects.equals(oldMetadata.getVersion(), newMetadata.getVersion())) {
                        return Mono.just(adaptReturnType(extension, old));
                    }

                    if (extension instanceof Unstructured || extension instanceof JsonExtension) {
                        // Ensure metadata normalization is reflected before schema validation.
                        extension.getMetadata().setCreationTimestamp(oldMetadata.getCreationTimestamp());
                        extension.getMetadata().setGenerateName(oldMetadata.getGenerateName());
                        converter.convertTo(extension);
                    }

                    var onlyStatusChanged = storage.isOnlyStatusChanged(old, newReal);
                    var updatedMono = storage.update(old, newReal);
                    if (!onlyStatusChanged) {
                        updatedMono = updatedMono.flatMap(updated -> Mono.fromCallable(() -> {
                                    watchers.onUpdate(old, updated);
                                    return updated;
                                })
                                .subscribeOn(this.scheduler));
                    }
                    return updatedMono.map(updated -> adaptReturnType(extension, updated));
                });
    }

    @SuppressWarnings("unchecked")
    private <E extends Extension, R extends Extension> Mono<E> deleteWithStorage(
            ExtensionStorage<R> storage, E extension) {
        schemeManager.get(extension.groupVersionKind());
        extension.getMetadata().setDeletionTimestamp(Instant.now());
        var realExt = (R) convertToRealExtension(extension);
        return storage.softDelete(realExt)
                .flatMap(deleted -> Mono.fromCallable(() -> {
                            watchers.onDelete(deleted);
                            return adaptReturnType(extension, deleted);
                        })
                        .subscribeOn(this.scheduler));
    }

    private Unstructured convertToUnstructured(Extension extension) {
        return Unstructured.OBJECT_MAPPER.convertValue(extension, Unstructured.class);
    }

    @SuppressWarnings("unchecked")
    private <E extends Extension> E adaptReturnType(E original, Extension result) {
        if (original instanceof Unstructured) {
            return (E) convertToUnstructured(result);
        }
        if (original instanceof JsonExtension) {
            return (E) new JsonExtension(objectMapper, result);
        }
        return (E) result;
    }

    /**
     * Create extension in store and update index. Please make sure subscribe on proper scheduler.
     *
     * @param oldExtension the extension to create
     * @param name the name of the extension
     * @param data the data of the extension
     * @param <E> the type of the extension
     * @return the created extension
     */
    @SuppressWarnings("unchecked")
    <E extends Extension> Mono<E> doCreate(E oldExtension, String name, byte[] data) {
        return Mono.defer(() -> {
            var type = (Class<E>) oldExtension.getClass();
            return client.create(name, data)
                    .map(created -> converter.convertFrom(type, created))
                    .flatMap(extension -> Mono.fromCallable(() -> {
                                this.indexEngine.insert(List.of(convertToRealExtension(extension)));
                                return extension;
                            })
                            .subscribeOn(this.scheduler))
                    .as(transactionalOperator::transactional)
                    .contextWrite(context -> context.put(IndexSnapshotWriteBarrier.INDEXED_WRITE, true));
        });
    }

    /**
     * Update extension in store and update index. Please make sure subscribe on proper scheduler.
     *
     * @param oldExtension the extension to update
     * @param name the name of the extension
     * @param version the version of the extension
     * @param data the data of the extension
     * @param <E> the type of the extension
     * @return the updated extension
     */
    @SuppressWarnings("unchecked")
    <E extends Extension> Mono<E> doUpdate(E oldExtension, String name, Long version, byte[] data) {
        return Mono.defer(() -> {
            var type = (Class<E>) oldExtension.getClass();
            return client.update(name, version, data)
                    .map(updated -> converter.convertFrom(type, updated))
                    .flatMap(extension -> Mono.fromCallable(() -> {
                                this.indexEngine.update(List.of(convertToRealExtension(extension)));
                                return extension;
                            })
                            .subscribeOn(this.scheduler))
                    .as(transactionalOperator::transactional)
                    .contextWrite(context -> context.put(IndexSnapshotWriteBarrier.INDEXED_WRITE, true));
        });
    }

    private Extension convertToRealExtension(Extension extension) {
        var gvk = extension.groupVersionKind();
        var realType = schemeManager.get(gvk).type();
        Extension realExtension = extension;
        if (extension instanceof Unstructured) {
            realExtension = Unstructured.OBJECT_MAPPER.convertValue(extension, realType);
        } else if (extension instanceof JsonExtension jsonExtension) {
            realExtension = jsonExtension.getObjectMapper().convertValue(jsonExtension, realType);
        }
        return realExtension;
    }

    @Override
    public void watch(Watcher watcher) {
        this.watchers.addWatcher(watcher);
    }

    private static boolean isOnlyStatusChanged(ObjectNode oldNode, ObjectNode newNode) {
        if (Objects.equals(oldNode, newNode)) {
            return false;
        }
        // WARNING!!!
        // Do not edit the ObjectNode
        var oldFields = new HashSet<String>();
        var newFields = new HashSet<String>();
        oldNode.fieldNames().forEachRemaining(oldFields::add);
        newNode.fieldNames().forEachRemaining(newFields::add);
        oldFields.remove("status");
        newFields.remove("status");
        if (!Objects.equals(oldFields, newFields)) {
            return false;
        }
        for (var field : oldFields) {
            if (!Objects.equals(oldNode.get(field), newNode.get(field))) {
                return false;
            }
        }
        return true;
    }
}
