package run.halo.app.extension.storage;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.SmartLifecycle;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import run.halo.app.extension.Extension;
import run.halo.app.extension.ExtensionConverter;
import run.halo.app.extension.ExtensionStoreUtil;
import run.halo.app.extension.Scheme;
import run.halo.app.extension.index.IndexSnapshotManager;
import run.halo.app.extension.store.ExtensionStore;
import run.halo.app.extension.store.ReactiveExtensionStoreClient;
import run.halo.app.infra.InitializationPhase;

/**
 * Generic startup coordinator that migrates legacy records from the single {@code extensions} table into dedicated
 * relational tables for every registered {@link ExtensionStorage} backed by SQL.
 *
 * <p>Migration progress is tracked in {@code extension_storage_migrations} using cursor-based batching so it is safe
 * for large datasets and idempotent across crash/restart recovery.
 */
@Slf4j
@Component
public class ExtensionDataMigrationCoordinator implements SmartLifecycle {

    private static final String TABLE_MIGRATIONS = "extension_storage_migrations";
    private static final String STATUS_RUNNING = "RUNNING";
    private static final String STATUS_COMPLETED = "COMPLETED";
    private static final int DEFAULT_BATCH_SIZE = 200;
    private static final Duration STARTUP_TIMEOUT = Duration.ofMinutes(30);

    private final ExtensionStorageRegistry storageRegistry;

    private final ReactiveExtensionStoreClient legacyStoreClient;

    private final ExtensionConverter extensionConverter;

    private final DatabaseClient databaseClient;

    private final boolean deleteLegacyData;

    private final int batchSize;

    private volatile boolean running;

    public ExtensionDataMigrationCoordinator(
            ExtensionStorageRegistry storageRegistry,
            ReactiveExtensionStoreClient legacyStoreClient,
            ExtensionConverter extensionConverter,
            DatabaseClient databaseClient,
            @Value("${halo.extension.storage.migration.delete-legacy-data:true}") boolean deleteLegacyData,
            @Value("${halo.extension.storage.migration.batch-size:" + DEFAULT_BATCH_SIZE + "}") int batchSize) {
        this.storageRegistry = storageRegistry;
        this.legacyStoreClient = legacyStoreClient;
        this.extensionConverter = extensionConverter;
        this.databaseClient = databaseClient;
        this.deleteLegacyData = deleteLegacyData;
        this.batchSize = Math.max(1, batchSize);
    }

    @Override
    public void start() {
        if (running) {
            return;
        }
        running = true;
        migrateAll().block(STARTUP_TIMEOUT);
    }

    @Override
    public void stop() {
        running = false;
    }

    @Override
    public boolean isRunning() {
        return running;
    }

    @Override
    public int getPhase() {
        return InitializationPhase.EXTENSION_STORAGE_MIGRATION.getPhase();
    }

    public Mono<Void> migrateAll() {
        var storages = storageRegistry.getRelationalStorages();
        if (storages.isEmpty()) {
            return Mono.empty();
        }
        Mono<Void> chain = Mono.empty();
        for (var storage : storages) {
            chain = chain.then(Mono.defer(() -> migrateStorage(storage)));
        }
        return chain;
    }

    public <E extends Extension> Mono<Void> migrateStorage(ExtensionStorage<E> storage) {
        var type = storage.extensionType();
        var scheme = Scheme.buildFromType(type);
        var prefix = ExtensionStoreUtil.buildStoreNamePrefix(scheme);

        return fetchMigrationRecord(prefix)
                .map(Optional::of)
                .defaultIfEmpty(Optional.empty())
                .flatMap(recordOpt -> {
                    if (recordOpt.isPresent()) {
                        var record = recordOpt.get();
                        if (STATUS_COMPLETED.equals(record.status())) {
                            log.debug("Relational storage migration already completed for {}", prefix);
                            return Mono.empty();
                        }
                        return runMigration(storage, prefix, record.lastCursor(), record.migratedCount());
                    }
                    return insertMigrationRecord(prefix).then(runMigration(storage, prefix, null, 0L));
                });
    }

    private <E extends Extension> Mono<Void> runMigration(
            ExtensionStorage<E> storage, String prefix, @Nullable String initialCursor, long initialCount) {
        var type = storage.extensionType();
        log.info(
                "Starting relational storage migration for {} (cursor={}, migrated={})",
                prefix,
                initialCursor,
                initialCount);

        return migrateBatches(storage, type, prefix, initialCursor, initialCount)
                .flatMap(totalMigrated -> {
                    Mono<Void> cleanup = deleteLegacyData ? deleteLegacyRows(prefix) : Mono.empty();
                    return cleanup.then(markCompleted(prefix, totalMigrated))
                            .doOnSuccess(ignored -> log.info(
                                    "Completed relational storage migration for {}, total migrated: {}",
                                    prefix,
                                    totalMigrated));
                });
    }

    private <E extends Extension> Mono<Long> migrateBatches(
            ExtensionStorage<E> storage, Class<E> type, String prefix, @Nullable String cursor, long migratedSoFar) {
        return legacyStoreClient.listBy(prefix, cursor, batchSize).collectList().flatMap(stores -> {
            if (stores.isEmpty()) {
                return Mono.just(migratedSoFar);
            }
            List<E> entities =
                    stores.stream().map(store -> convertStore(type, store)).toList();
            String nextCursor = stores.getLast().getName();
            long nextCount = migratedSoFar + entities.size();
            return storage.importBatch(entities)
                    .then(updateProgress(prefix, nextCursor, nextCount))
                    .then(Mono.defer(() -> migrateBatches(storage, type, prefix, nextCursor, nextCount)));
        });
    }

    private <E extends Extension> E convertStore(Class<E> type, ExtensionStore store) {
        return extensionConverter.convertFrom(type, store);
    }

    private Mono<Void> deleteLegacyRows(String prefix) {
        var prefixLike = escapeLike(prefix + "/") + "%";
        var checkpointName = IndexSnapshotManager.checkpointName(prefix);
        return databaseClient
                .sql("DELETE FROM extensions WHERE name LIKE :prefixPattern ESCAPE '\\' OR name = :checkpointName")
                .bind("prefixPattern", prefixLike)
                .bind("checkpointName", checkpointName)
                .fetch()
                .rowsUpdated()
                .doOnNext(deleted ->
                        log.info("Cleaned up {} legacy row(s) from extensions table for {}", deleted, prefix))
                .then();
    }

    private Mono<MigrationRecord> fetchMigrationRecord(String storageKey) {
        return databaseClient
                .sql("SELECT storage_key, status, migrated_count, last_cursor FROM " + TABLE_MIGRATIONS
                        + " WHERE storage_key = :storageKey")
                .bind("storageKey", storageKey)
                .map(row -> new MigrationRecord(
                        Objects.requireNonNull(RowReadUtils.readString(row, "storage_key")),
                        Objects.requireNonNull(RowReadUtils.readString(row, "status")),
                        Objects.requireNonNullElse(RowReadUtils.readLong(row, "migrated_count"), 0L),
                        RowReadUtils.readString(row, "last_cursor")))
                .one();
    }

    private Mono<Void> insertMigrationRecord(String storageKey) {
        return databaseClient
                .sql("INSERT INTO " + TABLE_MIGRATIONS
                        + " (storage_key, status, migrated_count, last_cursor, started_at, completed_at)"
                        + " VALUES (:storageKey, :status, 0, NULL, :startedAt, NULL)")
                .bind("storageKey", storageKey)
                .bind("status", STATUS_RUNNING)
                .bind("startedAt", Instant.now())
                .fetch()
                .rowsUpdated()
                .then();
    }

    private Mono<Void> updateProgress(String storageKey, String lastCursor, long migratedCount) {
        return databaseClient
                .sql("UPDATE " + TABLE_MIGRATIONS
                        + " SET last_cursor = :lastCursor, migrated_count = :migratedCount"
                        + " WHERE storage_key = :storageKey")
                .bind("lastCursor", lastCursor)
                .bind("migratedCount", migratedCount)
                .bind("storageKey", storageKey)
                .fetch()
                .rowsUpdated()
                .then();
    }

    private Mono<Void> markCompleted(String storageKey, long migratedCount) {
        return databaseClient
                .sql("UPDATE " + TABLE_MIGRATIONS
                        + " SET status = :status, migrated_count = :migratedCount, completed_at = :completedAt"
                        + " WHERE storage_key = :storageKey")
                .bind("status", STATUS_COMPLETED)
                .bind("migratedCount", migratedCount)
                .bind("completedAt", Instant.now())
                .bind("storageKey", storageKey)
                .fetch()
                .rowsUpdated()
                .then();
    }

    private static String escapeLike(String value) {
        return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private record MigrationRecord(
            String storageKey,
            String status,
            long migratedCount,
            @Nullable String lastCursor) {}
}
