package run.halo.app.migration.impl;

import static java.nio.file.Files.deleteIfExists;
import static java.util.Comparator.comparing;
import static org.apache.commons.io.FilenameUtils.isExtension;
import static org.springframework.util.FileSystemUtils.copyRecursively;
import static run.halo.app.infra.utils.FileUtils.checkDirectoryTraversal;
import static run.halo.app.infra.utils.FileUtils.copyRecursively;
import static run.halo.app.infra.utils.FileUtils.createTempDir;
import static run.halo.app.infra.utils.FileUtils.deleteRecursivelyAndSilently;

import java.io.IOException;
import java.io.PushbackInputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import java.util.stream.BaseStream;
import java.util.zip.ZipInputStream;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.reactivestreams.Publisher;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.ReactiveTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.reactive.TransactionalOperator;
import org.springframework.transaction.support.DefaultTransactionDefinition;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebInputException;
import reactor.core.Exceptions;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;
import run.halo.app.extension.Extension;
import run.halo.app.extension.ExtensionConverter;
import run.halo.app.extension.ExtensionStoreUtil;
import run.halo.app.extension.Scheme;
import run.halo.app.extension.index.IndexSnapshotManager;
import run.halo.app.extension.index.IndexSnapshotWriteBarrier;
import run.halo.app.extension.storage.ExtensionStorage;
import run.halo.app.extension.storage.ExtensionStorageRegistry;
import run.halo.app.extension.store.ExtensionStore;
import run.halo.app.extension.store.ExtensionStoreRepository;
import run.halo.app.infra.BackupRootGetter;
import run.halo.app.infra.exception.BackupMalformedException;
import run.halo.app.infra.exception.BackupPasswordRequiredException;
import run.halo.app.infra.exception.NotFoundException;
import run.halo.app.infra.properties.HaloProperties;
import run.halo.app.infra.utils.FileUtils;
import run.halo.app.migration.Backup;
import run.halo.app.migration.BackupFile;
import run.halo.app.migration.MigrationService;
import tools.jackson.core.util.MinimalPrettyPrinter;
import tools.jackson.databind.MappingIterator;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

@Slf4j
@Service
class MigrationServiceImpl implements MigrationService, InitializingBean {

    private static final int BATCH_SIZE = 100;

    private static final String BACKUP_STORE_PREFIX =
            ExtensionStoreUtil.buildStoreNamePrefix(Scheme.buildFromType(Backup.class)) + "/";

    private final ExtensionStoreRepository repository;

    private final IndexSnapshotWriteBarrier snapshotWrites;

    private final HaloProperties haloProperties;

    private final BackupRootGetter backupRoot;

    private final ReactiveTransactionManager txManager;

    private final R2dbcEntityTemplate entityTemplate;

    private final ExtensionStorageRegistry storageRegistry;

    private final @Nullable ExtensionConverter extensionConverter;

    MigrationServiceImpl(
            ExtensionStoreRepository repository,
            IndexSnapshotWriteBarrier snapshotWrites,
            HaloProperties haloProperties,
            BackupRootGetter backupRoot,
            ReactiveTransactionManager txManager,
            R2dbcEntityTemplate entityTemplate) {
        this(
                repository,
                snapshotWrites,
                haloProperties,
                backupRoot,
                txManager,
                entityTemplate,
                ExtensionStorageRegistry.empty(),
                null);
    }

    @Autowired
    MigrationServiceImpl(
            ExtensionStoreRepository repository,
            IndexSnapshotWriteBarrier snapshotWrites,
            HaloProperties haloProperties,
            BackupRootGetter backupRoot,
            ReactiveTransactionManager txManager,
            R2dbcEntityTemplate entityTemplate,
            @Nullable ExtensionStorageRegistry storageRegistry,
            @Nullable ExtensionConverter extensionConverter) {
        this.repository = repository;
        this.snapshotWrites = snapshotWrites;
        this.haloProperties = haloProperties;
        this.backupRoot = backupRoot;
        this.txManager = txManager;
        this.entityTemplate = entityTemplate;
        this.storageRegistry = Objects.requireNonNullElseGet(storageRegistry, ExtensionStorageRegistry::empty);
        this.extensionConverter = extensionConverter;
    }

    private final Set<String> excludes = Set.of(
            "**/.git/**",
            "**/node_modules/**",
            "backups/**",
            "db/**",
            "logs/**",
            "indices/**",
            "docker-compose.yaml",
            "docker-compose.yml",
            "mysql/**",
            "mysqlBackup/**",
            "**/.idea/**",
            "**/.vscode/**",
            "attachments/thumbnails/**");

    private final ObjectMapper objectMapper = JsonMapper.builder()
            .defaultPrettyPrinter(new MinimalPrettyPrinter())
            .build();

    private final DateTimeFormatter dateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMddHHmmss")
            .withLocale(Locale.getDefault())
            .withZone(ZoneId.systemDefault());

    private final Scheduler scheduler = Schedulers.newBoundedElastic(10, 1_00, "migration-worker");

    DateTimeFormatter getDateTimeFormatter() {
        return dateTimeFormatter;
    }

    ObjectMapper getObjectMapper() {
        return objectMapper;
    }

    Path getBackupsRoot() {
        return backupRoot.get();
    }

    @Override
    public Mono<Void> backup(Backup backup) {
        return Mono.usingWhen(
                createTempDir("halo-full-backup-", scheduler),
                tempDir -> backupExtensions(tempDir)
                        .then(Mono.defer(() -> backupWorkDir(tempDir)))
                        .then(Mono.defer(() -> packageBackup(tempDir, backup))),
                tempDir -> deleteRecursivelyAndSilently(tempDir, scheduler));
    }

    @Override
    public Mono<Resource> download(Backup backup) {
        return Mono.create(sink -> {
            var status = backup.getStatus();
            if (!Backup.Phase.SUCCEEDED.equals(status.getPhase()) || status.getFilename() == null) {
                sink.error(new ServerWebInputException("Current backup is not downloadable."));
                return;
            }
            var backupsRoot = getBackupsRoot();
            var backupFile = backupsRoot.resolve(status.getFilename());
            checkDirectoryTraversal(backupsRoot, backupFile);
            var resource = new FileSystemResource(backupFile);
            if (!resource.exists()) {
                sink.error(new NotFoundException(
                        "problemDetail.migration.backup.notFound",
                        new Object[] {},
                        "Backup file doesn't exist or deleted."));
                return;
            }
            sink.success(resource);
        });
    }

    @Override
    public Mono<Void> restore(Publisher<DataBuffer> content, String password) {
        var tx = TransactionalOperator.create(txManager);
        return snapshotWrites
                .invalidateAll()
                .then(Mono.defer(() -> Mono.usingWhen(
                        createTempDir("halo-restore-", scheduler),
                        tempDir -> unpackBackup(content, tempDir, password)
                                .then(Mono.defer(() ->
                                        // This step skips index verification such as unique index.
                                        // In order to avoid index conflicts after recovery or
                                        // OptimisticLockingFailureException when updating the same record,
                                        // so we need to truncate all extension stores before saving(create or
                                        // update).
                                        repository
                                                .deleteAll()
                                                .then(truncateRelationalStorages())
                                                .then(restoreExtensions(tempDir))
                                                .as(tx::transactional)))
                                .then(Mono.defer(() -> restoreWorkdir(tempDir))),
                        tempDir -> deleteRecursivelyAndSilently(tempDir, scheduler))));
    }

    @Override
    public Mono<Void> cleanup(Backup backup) {
        return Mono.<Void>create(sink -> {
                    var status = backup.getStatus();
                    if (status == null || !StringUtils.hasText(status.getFilename())) {
                        sink.success();
                        return;
                    }
                    var filename = status.getFilename();
                    var backupsRoot = getBackupsRoot();
                    var backupFile = backupsRoot.resolve(filename);
                    try {
                        checkDirectoryTraversal(backupsRoot, backupFile);
                        deleteIfExists(backupFile);
                        sink.success();
                    } catch (IOException e) {
                        sink.error(e);
                    }
                })
                .subscribeOn(scheduler);
    }

    @Override
    public Flux<BackupFile> getBackupFiles() {
        return Flux.using(() -> Files.list(getBackupsRoot()), Flux::fromStream, BaseStream::close)
                .filter(Files::isRegularFile)
                .filter(Files::isReadable)
                .filter(path -> {
                    var filename = path.getFileName().toString();
                    return isExtension(filename, "zip") || isExtension(filename, "enc");
                })
                .map(this::toBackupFile)
                .sort(comparing(BackupFile::getLastModifiedTime).reversed().thenComparing(BackupFile::getFilename))
                .subscribeOn(this.scheduler);
    }

    @Override
    public Mono<BackupFile> getBackupFile(String filename) {
        return Mono.fromCallable(() -> {
                    var backupsRoot = getBackupsRoot();
                    var backupFilePath = backupsRoot.resolve(filename);
                    checkDirectoryTraversal(backupsRoot, backupFilePath);
                    if (Files.notExists(backupFilePath)) {
                        return null;
                    }
                    return toBackupFile(backupFilePath);
                })
                .subscribeOn(this.scheduler);
    }

    private BackupFile toBackupFile(Path path) {
        var backupFile = new BackupFile();
        backupFile.setPath(path);
        backupFile.setFilename(path.getFileName().toString());
        try {
            backupFile.setSize(Files.size(path));
            backupFile.setLastModifiedTime(Files.getLastModifiedTime(path).toInstant());
            return backupFile;
        } catch (IOException e) {
            throw Exceptions.propagate(e);
        }
    }

    private Mono<Void> restoreWorkdir(Path backupRoot) {
        return Mono.<Void>create(sink -> {
                    try {
                        var workdir = backupRoot.resolve("workdir");
                        if (Files.exists(workdir)) {
                            copyRecursively(workdir, haloProperties.getWorkDir());
                        }
                        sink.success();
                    } catch (IOException e) {
                        sink.error(e);
                    }
                })
                .subscribeOn(scheduler);
    }

    private Mono<Void> restoreExtensions(Path backupRoot) {
        var extensionsPath = backupRoot.resolve("extensions.data");
        if (Files.notExists(extensionsPath)) {
            return Mono.error(new BackupMalformedException(
                    "Extensions data file not found.",
                    null,
                    "problemDetail.migration.backup.extensionsNotFound",
                    null));
        }
        var reader = objectMapper.readerFor(ExtensionStore.class);
        var total = new AtomicInteger(0);
        return Mono.<Void, MappingIterator<ExtensionStore>>using(
                        () -> reader.readValues(extensionsPath.toFile()),
                        itr -> Flux.fromIterable(() -> itr)
                                // reset version
                                .filter(Predicate.not(MigrationServiceImpl::isInBlocklist))
                                .doOnNext(extensionStore -> extensionStore.setVersion(null))
                                .buffer(100)
                                .concatMap(batch -> restoreBatch(batch, total))
                                .then()
                                .doOnSuccess(ignored -> log.info(
                                        "Extension stores restore completed, total {} record(s) restored.",
                                        total.get())),
                        FileUtils::closeQuietly)
                .subscribeOn(scheduler);
    }

    private Mono<Void> unpackBackup(Publisher<DataBuffer> content, Path target, String password) {
        var unpack = Mono.<Void>fromCallable(() -> {
                    try (var is = DataBufferUtils.subscriberInputStream(content, 1);
                            var input = new PushbackInputStream(is, BackupEncryption.HEADER_LENGTH)) {
                        var header = new byte[BackupEncryption.HEADER_LENGTH];
                        var read = input.readNBytes(header, 0, header.length);
                        if (read < header.length) {
                            header = Arrays.copyOf(header, read);
                        }
                        if (BackupEncryption.isEncrypted(header)) {
                            if (!StringUtils.hasLength(password)) {
                                throw new BackupPasswordRequiredException();
                            }
                            try (var zipInput = new ZipInputStream(BackupEncryption.decrypt(input, header, password))) {
                                FileUtils.unzip(zipInput, target);
                            } catch (IOException e) {
                                throw new BackupMalformedException(
                                        "Invalid backup password or corrupted backup file.",
                                        e,
                                        "problemDetail.migration.backup.invalidPassword",
                                        null);
                            }
                        } else {
                            input.unread(header);
                            try (var zipInput = new ZipInputStream(input)) {
                                FileUtils.unzip(zipInput, target);
                            }
                        }
                        return null;
                    }
                })
                .subscribeOn(scheduler);
        return unpack.onErrorMap(
                IOException.class,
                e -> new BackupMalformedException(
                        "The backup file is malformed, corrupted, or incompatible with the current Halo version.",
                        e,
                        "problemDetail.migration.backup.malformed",
                        null));
    }

    private Mono<Void> packageBackup(Path baseDir, Backup backup) {
        return Mono.fromCallable(() -> {
                    var backupsFolder = getBackupsRoot();
                    Files.createDirectories(backupsFolder);
                    var backupName = backup.getMetadata().getName();
                    var startTimestamp = backup.getStatus().getStartTimestamp();
                    var timePart = this.dateTimeFormatter.format(startTimestamp);
                    var annotations = backup.getMetadata().getAnnotations();
                    var password = annotations == null ? null : annotations.get(Backup.PASSWORD_ANNOTATION);
                    var encrypted = StringUtils.hasLength(password);
                    var extension = encrypted ? ".zip.enc" : ".zip";
                    var backupFile = backupsFolder.resolve(timePart + '-' + backupName + extension);
                    if (encrypted) {
                        try (var output = BackupEncryption.encrypt(Files.newOutputStream(backupFile), password)) {
                            FileUtils.zip(baseDir, output);
                        }
                    } else {
                        FileUtils.zip(baseDir, backupFile);
                    }
                    backup.getStatus().setFilename(backupFile.getFileName().toString());
                    backup.getStatus().setSize(Files.size(backupFile));
                    return backupsFolder;
                })
                .subscribeOn(scheduler)
                .then();
    }

    private Mono<Void> backupWorkDir(Path baseDir) {
        return Mono.fromCallable(() -> {
                    var workdirPath = Files.createDirectory(baseDir.resolve("workdir"));
                    copyRecursively(haloProperties.getWorkDir(), workdirPath, excludes);
                    return workdirPath;
                })
                .subscribeOn(scheduler)
                .then();
    }

    private Mono<Void> backupExtensions(Path baseDir) {
        var total = new AtomicInteger(0);
        var excludes = new AtomicInteger(0);
        return Mono.fromCallable(() -> Files.createFile(baseDir.resolve("extensions.data")))
                .subscribeOn(scheduler)
                .flatMap(extensionsPath -> Mono.usingWhen(
                        Mono.fromCallable(() -> objectMapper
                                        .writerFor(ExtensionStore.class)
                                        .writeValuesAsArray(extensionsPath.toFile()))
                                .subscribeOn(scheduler),
                        seqWriter -> fetchAllExtensionStores(BATCH_SIZE)
                                .filter(extensionStore -> {
                                    if (isInBlocklist(extensionStore)) {
                                        excludes.incrementAndGet();
                                        return false;
                                    }
                                    return true;
                                })
                                .buffer(100)
                                .publishOn(scheduler)
                                .concatMap(stores -> Mono.fromCallable(() -> {
                                    total.addAndGet(stores.size());
                                    seqWriter.writeAll(stores);
                                    log.debug("Backed up {} extension stores so far...", total.get());
                                    return null;
                                }))
                                .then()
                                .doOnSuccess(ignored -> log.info("""
                            Extension stores backup completed, total {} record(s) backed up, \
                            {} record(s) excluded.""", total.get(), excludes.get())),
                        seqWriter -> Mono.fromCallable(() -> {
                                    seqWriter.flush();
                                    FileUtils.closeQuietly(seqWriter);
                                    return null;
                                })
                                .subscribeOn(scheduler)));
    }

    private Flux<ExtensionStore> fetchAllExtensionStores(int batchSize) {
        var txDefinition = new DefaultTransactionDefinition(TransactionDefinition.withDefaults());
        txDefinition.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
        txDefinition.setReadOnly(true);
        var tx = TransactionalOperator.create(txManager, txDefinition);
        Flux<ExtensionStore> legacyStores = entityTemplate
                .select(ExtensionStore.class)
                .withFetchSize(batchSize)
                .all();
        var relationalStorages = storageRegistry.getRelationalStorages();
        if (relationalStorages.isEmpty() || extensionConverter == null) {
            return legacyStores.as(tx::transactional);
        }
        Flux<ExtensionStore> relationalStores = Flux.fromIterable(relationalStorages)
                .concatMap(storage -> storage.exportAll().map(extensionConverter::convertTo));
        return Flux.concat(legacyStores, relationalStores).as(tx::transactional);
    }

    private Mono<Void> truncateRelationalStorages() {
        var relationalStorages = storageRegistry.getRelationalStorages();
        if (relationalStorages.isEmpty()) {
            return Mono.empty();
        }
        return Flux.fromIterable(relationalStorages)
                .concatMap(ExtensionStorage::truncateAll)
                .then();
    }

    private Mono<Void> restoreBatch(List<ExtensionStore> batch, AtomicInteger total) {
        var legacyBatch = new ArrayList<ExtensionStore>();
        var relationalBatches = new LinkedHashMap<ExtensionStorage<?>, List<ExtensionStore>>();

        for (var store : batch) {
            var storageOpt = extensionConverter == null
                    ? java.util.Optional.<ExtensionStorage<?>>empty()
                    : storageRegistry.findByStoreName(store.getName());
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
                : repository
                        .saveAll(legacyBatch)
                        .doOnNext(store -> logRestored(store.getName(), total))
                        .then();

        Mono<Void> relationalRestore = Flux.fromIterable(relationalBatches.entrySet())
                .concatMap(entry -> importRelationalBatch(entry.getKey(), entry.getValue(), total))
                .then();

        return legacyRestore.then(relationalRestore);
    }

    private <E extends Extension> Mono<Void> importRelationalBatch(
            ExtensionStorage<E> storage, List<ExtensionStore> stores, AtomicInteger total) {
        var converter = Objects.requireNonNull(extensionConverter, "ExtensionConverter is required");
        var entities = stores.stream()
                .map(store -> converter.convertFrom(storage.extensionType(), store))
                .toList();
        return storage.importBatch(entities)
                .doOnSuccess(ignored -> stores.forEach(store -> logRestored(store.getName(), total)));
    }

    private void logRestored(String storeName, AtomicInteger total) {
        var t = total.incrementAndGet();
        if (t % BATCH_SIZE == 0) {
            log.info("Restored {} extension stores so far...", t);
        }
        if (log.isDebugEnabled()) {
            log.debug("Restored extension store: {}", storeName);
        }
    }

    @Override
    public void afterPropertiesSet() throws Exception {
        Files.createDirectories(getBackupsRoot());
    }

    private static boolean isInBlocklist(ExtensionStore store) {
        return store.getName().startsWith(BACKUP_STORE_PREFIX)
                || store.getName().startsWith(IndexSnapshotManager.CHECKPOINT_PREFIX);
    }
}
