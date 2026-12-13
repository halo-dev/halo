package run.halo.app.extension.storage;

import io.r2dbc.spi.Readable;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Sort;
import org.springframework.data.util.Predicates;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.transaction.ReactiveTransactionManager;
import org.springframework.transaction.reactive.TransactionalOperator;
import org.springframework.util.Assert;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import run.halo.app.extension.Extension;
import run.halo.app.extension.ListOptions;
import run.halo.app.extension.ListResult;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.MetadataOperator;
import run.halo.app.extension.PageRequest;
import run.halo.app.infra.exception.DuplicateNameException;
import run.halo.app.infra.utils.JacksonUtils;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reusable abstract base class for migrating any {@link Extension} model to a dedicated relational table.
 *
 * <p>Executes all CRUD, pagination, sorting, counting, and label queries purely via SQL through
 * {@link DatabaseClient}—completely bypassing both the single-table {@code extensions} store and Halo's in-memory index
 * engine.
 *
 * @param <E> the extension type
 */
public abstract class RelationalExtensionStorage<E extends Extension> implements ExtensionStorage<E> {

    private static final int HYDRATION_CHUNK_SIZE = 200;

    private static final JsonMapper JSON_MAPPER = JacksonUtils.MAPPER;

    private static final TypeReference<Set<String>> STRING_SET_TYPE = new TypeReference<>() {};

    private static final TypeReference<Map<String, String>> STRING_MAP_TYPE = new TypeReference<>() {};

    protected final DatabaseClient databaseClient;

    protected final TransactionalOperator transactionalOperator;

    protected final LabelStorageStrategy labelStorage;

    protected final SqlQueryTranslator queryTranslator;

    private final RelationalEntityMapping<E> mapping;

    private final String insertSql;

    private final String updateSql;

    private final String fetchByNameSql;

    protected RelationalExtensionStorage(
            DatabaseClient databaseClient,
            ReactiveTransactionManager transactionManager,
            LabelStorageStrategy labelStorage,
            SqlQueryTranslator queryTranslator,
            RelationalEntityMapping<E> mapping) {
        this.databaseClient = databaseClient;
        this.transactionalOperator = TransactionalOperator.create(transactionManager);
        this.labelStorage = labelStorage;
        this.queryTranslator = queryTranslator;
        this.mapping = mapping;
        this.insertSql = buildInsertSql(mapping);
        this.updateSql = buildUpdateSql(mapping);
        this.fetchByNameSql = buildFetchByNameSql(mapping);
    }

    public RelationalEntityMapping<E> mapping() {
        return mapping;
    }

    @Override
    public Class<E> extensionType() {
        return mapping.extensionType();
    }

    @Override
    public boolean usesInMemoryIndex() {
        return false;
    }

    @Override
    public Mono<E> fetch(String name) {
        if (!StringUtils.hasText(name)) {
            return Mono.empty();
        }
        return databaseClient
                .sql(fetchByNameSql)
                .bind(RelationalEntityMapping.COL_NAME, name)
                .map(this::readEntityWithoutRelations)
                .one()
                .flatMap(this::hydrateSingle);
    }

    @Override
    public Mono<E> create(E extension) {
        return Mono.defer(() -> {
                    var metadata = extension.getMetadata();
                    Assert.notNull(metadata, "Extension metadata must not be null");
                    Assert.hasText(metadata.getName(), "Extension metadata.name must not be blank");
                    long initialVersion = 0L;
                    metadata.setVersion(initialVersion);
                    return executeInsert(extension, initialVersion)
                            .then(insertRelations(extension))
                            .thenReturn(extension)
                            .onErrorMap(
                                    DuplicateKeyException.class,
                                    t -> new DuplicateNameException("Duplicate name detected.", t))
                            .onErrorMap(
                                    DataIntegrityViolationException.class,
                                    t -> isDuplicateConstraintViolation(t)
                                            ? new DuplicateNameException("Duplicate name detected.", t)
                                            : t);
                })
                .as(transactionalOperator::transactional);
    }

    @Override
    public Mono<E> update(E extension) {
        return update(null, extension);
    }

    @Override
    public Mono<E> update(@Nullable E previous, E extension) {
        boolean labelsChanged = previous == null
                || !mapsEqual(
                        previous.getMetadata() == null
                                ? null
                                : previous.getMetadata().getLabels(),
                        extension.getMetadata() == null
                                ? null
                                : extension.getMetadata().getLabels());
        boolean multiValuesChanged = multiValuesChanged(previous, extension);
        return doUpdate(extension, labelsChanged, multiValuesChanged);
    }

    @Override
    public Mono<E> softDelete(E extension) {
        // Callers such as UserReconciler and UserServiceImpl may mutate multi-value source fields
        // (e.g. clearing RoleBinding.subjects) before calling delete(), so keep child projections in sync.
        return doUpdate(extension, false, !mapping.multiValueFields().isEmpty());
    }

    private Mono<E> doUpdate(E extension, boolean labelsChanged, boolean multiValuesChanged) {
        return Mono.defer(() -> {
                    var metadata = extension.getMetadata();
                    Assert.notNull(metadata, "Extension metadata must not be null");
                    Assert.hasText(metadata.getName(), "Extension metadata.name must not be blank");
                    var expectedVersion = metadata.getVersion();
                    if (expectedVersion == null) {
                        return Mono.error(new OptimisticLockingFailureException(
                                "Cannot update extension without version: " + metadata.getName()));
                    }
                    long nextVersion = expectedVersion + 1L;
                    return executeUpdate(extension, expectedVersion, nextVersion)
                            .flatMap(rowsUpdated -> {
                                if (rowsUpdated == 0L) {
                                    return Mono.error(new OptimisticLockingFailureException(
                                            "Failed to update " + mapping.tableName() + " with name '"
                                                    + metadata.getName() + "' and version " + expectedVersion));
                                }
                                metadata.setVersion(nextVersion);
                                return syncRelations(extension, labelsChanged, multiValuesChanged)
                                        .thenReturn(extension);
                            });
                })
                .as(transactionalOperator::transactional);
    }

    @Override
    public Mono<Void> hardDelete(String name, @Nullable Long version) {
        Assert.hasText(name, "Extension name must not be blank");
        return Mono.defer(() -> {
                    var sql = version == null
                            ? "DELETE FROM " + mapping.tableName() + " WHERE name = :name"
                            : "DELETE FROM " + mapping.tableName() + " WHERE name = :name AND version = :version";
                    var spec = databaseClient.sql(sql).bind("name", name);
                    if (version != null) {
                        spec = spec.bind("version", version);
                    }
                    return spec.fetch().rowsUpdated().flatMap(rowsDeleted -> {
                        if (rowsDeleted == 0L) {
                            if (version == null) {
                                return Mono.empty();
                            }
                            return databaseClient
                                    .sql("SELECT 1 FROM " + mapping.tableName() + " WHERE name = :name")
                                    .bind("name", name)
                                    .map(row -> Boolean.TRUE)
                                    .one()
                                    .flatMap(exists -> Mono.<Void>error(new OptimisticLockingFailureException(
                                            "Failed to delete " + mapping.tableName() + " with name '" + name
                                                    + "' and version " + version)));
                        }
                        return deleteMultiValues(name).then(labelStorage.deleteLabels(mapping.resourceType(), name));
                    });
                })
                .as(transactionalOperator::transactional);
    }

    @Override
    public Flux<E> list(@Nullable Predicate<E> predicate, @Nullable Comparator<E> comparator) {
        return listAll(null, Sort.by(Sort.Order.asc("metadata.name")))
                .filter(predicate == null ? Predicates.isTrue() : predicate)
                .sort(comparator == null ? Comparator.naturalOrder() : comparator);
    }

    @Override
    public Flux<E> listAll(@Nullable ListOptions options, @Nullable Sort sort) {
        var query = queryTranslator.buildSelectEntities(mapping, options, sort, null, null);
        return query.bindings()
                .bindTo(databaseClient.sql(query.sql()))
                .map(this::readEntityWithoutRelations)
                .all()
                .buffer(HYDRATION_CHUNK_SIZE)
                .concatMap(this::hydrateBatch);
    }

    @Override
    public Flux<String> listAllNames(@Nullable ListOptions options, @Nullable Sort sort) {
        var query = queryTranslator.buildSelectNames(mapping, options, sort, null, null);
        return query.bindings()
                .bindTo(databaseClient.sql(query.sql()))
                .map(row -> Objects.requireNonNull(RowReadUtils.readString(row, RelationalEntityMapping.COL_NAME)))
                .all();
    }

    @Override
    public Flux<String> listTopNames(@Nullable ListOptions options, @Nullable Sort sort, int topN) {
        Assert.isTrue(topN > 0, "topN must be greater than 0");
        var query = queryTranslator.buildSelectNames(mapping, options, sort, topN, null);
        return query.bindings()
                .bindTo(databaseClient.sql(query.sql()))
                .map(row -> Objects.requireNonNull(RowReadUtils.readString(row, RelationalEntityMapping.COL_NAME)))
                .all();
    }

    @Override
    public Mono<ListResult<E>> listBy(@Nullable ListOptions options, PageRequest page) {
        var pageQuery = queryTranslator.buildSelectPage(mapping, options, page, false);
        var itemsMono = pageQuery
                .bindings()
                .bindTo(databaseClient.sql(pageQuery.sql()))
                .map(this::readEntityWithoutRelations)
                .all()
                .collectList()
                .flatMap(items -> hydrateBatch(items).collectList());

        return itemsMono.flatMap(items -> {
            int pageNumber = page.getPageNumber();
            int pageSize = page.getPageSize();
            if (pageSize <= 0) {
                return Mono.just(new ListResult<>(pageNumber, pageSize, items.size(), items));
            }
            if (pageNumber == 1 && items.size() < pageSize) {
                // Fast path: first page is not full, so total equals items.size() without an extra COUNT query.
                return Mono.just(new ListResult<>(pageNumber, pageSize, items.size(), items));
            }
            return countBy(options).map(total -> new ListResult<>(pageNumber, pageSize, total, items));
        });
    }

    @Override
    public Mono<ListResult<String>> listNamesBy(@Nullable ListOptions options, PageRequest page) {
        var pageQuery = queryTranslator.buildSelectPage(mapping, options, page, true);
        var namesMono = pageQuery
                .bindings()
                .bindTo(databaseClient.sql(pageQuery.sql()))
                .map(row -> Objects.requireNonNull(RowReadUtils.readString(row, RelationalEntityMapping.COL_NAME)))
                .all()
                .collectList();

        return namesMono.flatMap(names -> {
            int pageNumber = page.getPageNumber();
            int pageSize = page.getPageSize();
            if (pageSize <= 0) {
                return Mono.just(new ListResult<>(pageNumber, pageSize, names.size(), names));
            }
            if (pageNumber == 1 && names.size() < pageSize) {
                return Mono.just(new ListResult<>(pageNumber, pageSize, names.size(), names));
            }
            return countBy(options).map(total -> new ListResult<>(pageNumber, pageSize, total, names));
        });
    }

    @Override
    public Mono<Long> countBy(@Nullable ListOptions options) {
        var countQuery = queryTranslator.buildCount(mapping, options);
        return countQuery
                .bindings()
                .bindTo(databaseClient.sql(countQuery.sql()))
                .map(row -> Objects.requireNonNullElse(row.get(0, Long.class), 0L))
                .one()
                .defaultIfEmpty(0L);
    }

    @Override
    public Flux<E> exportAll() {
        return listAll(null, Sort.by(Sort.Order.asc("metadata.name")));
    }

    @Override
    public Mono<Void> truncateAll() {
        return Mono.defer(() -> deleteAllMultiValues()
                        .then(labelStorage.deleteAllByResourceType(mapping.resourceType()))
                        .then(databaseClient
                                .sql("DELETE FROM " + mapping.tableName())
                                .fetch()
                                .rowsUpdated()
                                .then()))
                .as(transactionalOperator::transactional);
    }

    @Override
    public Mono<Void> importBatch(List<E> extensions) {
        if (CollectionUtils.isEmpty(extensions)) {
            return Mono.empty();
        }
        return Flux.fromIterable(extensions)
                .concatMap(this::upsertForImport)
                .then()
                .as(transactionalOperator::transactional);
    }

    private Mono<Void> upsertForImport(E extension) {
        var metadata = extension.getMetadata();
        Assert.notNull(metadata, "Extension metadata must not be null");
        var name = metadata.getName();
        Assert.hasText(name, "Extension metadata.name must not be blank");
        if (metadata.getCreationTimestamp() == null) {
            metadata.setCreationTimestamp(Instant.now());
        }
        long preservedVersion = metadata.getVersion() == null ? 0L : metadata.getVersion();
        metadata.setVersion(preservedVersion);

        // Idempotent import: if row already exists (e.g. crash recovery), replace cleanly.
        var deleteExisting = databaseClient
                .sql("DELETE FROM " + mapping.tableName() + " WHERE name = :name")
                .bind("name", name)
                .fetch()
                .rowsUpdated();
        return deleteExisting.then(executeInsert(extension, preservedVersion)).then(syncRelations(extension));
    }

    private Mono<Void> executeInsert(E extension, long version) {
        var metadata = extension.getMetadata();
        var entityValues = mapping.extractEntityColumns(extension);
        var spec = databaseClient.sql(insertSql);
        spec = bindMetadataColumns(spec, metadata, version);
        spec = bindEntityColumns(spec, entityValues);
        return spec.fetch().rowsUpdated().then();
    }

    private Mono<Long> executeUpdate(E extension, long expectedVersion, long nextVersion) {
        var metadata = extension.getMetadata();
        var entityValues = mapping.extractEntityColumns(extension);
        var spec = databaseClient.sql(updateSql);
        spec = bindMetadataColumns(spec, metadata, nextVersion);
        spec = bindEntityColumns(spec, entityValues);
        spec = spec.bind("expected_version", expectedVersion);
        return spec.fetch().rowsUpdated();
    }

    private DatabaseClient.GenericExecuteSpec bindMetadataColumns(
            DatabaseClient.GenericExecuteSpec spec, run.halo.app.extension.MetadataOperator metadata, long version) {
        var current = spec.bind(RelationalEntityMapping.COL_NAME, metadata.getName());
        current = bindNullable(
                current, RelationalEntityMapping.COL_GENERATE_NAME, metadata.getGenerateName(), String.class);
        current = current.bind(RelationalEntityMapping.COL_VERSION, version);
        current = current.bind(RelationalEntityMapping.COL_CREATION_TIMESTAMP, metadata.getCreationTimestamp());
        current = bindNullable(
                current,
                RelationalEntityMapping.COL_DELETION_TIMESTAMP,
                metadata.getDeletionTimestamp(),
                Instant.class);
        current = bindNullable(
                current,
                RelationalEntityMapping.COL_FINALIZERS,
                serializeFinalizers(metadata.getFinalizers()),
                String.class);
        current = bindNullable(
                current,
                RelationalEntityMapping.COL_ANNOTATIONS,
                serializeAnnotations(metadata.getAnnotations()),
                String.class);
        return current;
    }

    private DatabaseClient.GenericExecuteSpec bindEntityColumns(
            DatabaseClient.GenericExecuteSpec spec, Map<String, @Nullable Object> entityValues) {
        var current = spec;
        for (var colSpec : mapping.entityColumns()) {
            var value = entityValues.get(colSpec.columnName());
            if (value instanceof Enum<?> enumVal) {
                value = enumVal.name();
            }
            var bindType = colSpec.javaType().isEnum() ? String.class : colSpec.javaType();
            current = bindNullable(current, colSpec.columnName(), value, bindType);
        }
        return current;
    }

    private static DatabaseClient.GenericExecuteSpec bindNullable(
            DatabaseClient.GenericExecuteSpec spec, String name, @Nullable Object value, Class<?> type) {
        return value == null ? spec.bindNull(name, type) : spec.bind(name, value);
    }

    private Mono<Void> insertRelations(E extension) {
        var name = extension.getMetadata().getName();
        var labels = extension.getMetadata().getLabels();
        return labelStorage.insertLabels(mapping.resourceType(), name, labels).then(insertMultiValues(extension));
    }

    private Mono<Void> syncRelations(E extension) {
        return syncRelations(extension, true, true);
    }

    private Mono<Void> syncRelations(E extension, boolean syncLabels, boolean syncMultiValues) {
        var name = extension.getMetadata().getName();
        var labels = extension.getMetadata().getLabels();
        Mono<Void> labelsMono =
                syncLabels ? labelStorage.replaceLabels(mapping.resourceType(), name, labels) : Mono.empty();
        Mono<Void> multiMono = syncMultiValues ? replaceMultiValues(extension) : Mono.empty();
        return labelsMono.then(multiMono);
    }

    private boolean multiValuesChanged(@Nullable E previous, E current) {
        if (mapping.multiValueFields().isEmpty()) {
            return false;
        }
        if (previous == null) {
            return true;
        }
        for (var field : mapping.multiValueFields()) {
            var fieldName = field.fieldName();
            if (!Objects.equals(
                    normalizeMulti(mapping.multiValue(previous, fieldName)),
                    normalizeMulti(mapping.multiValue(current, fieldName)))) {
                return true;
            }
        }
        return false;
    }

    private static Set<String> normalizeMulti(@Nullable Set<String> values) {
        if (CollectionUtils.isEmpty(values)) {
            return Set.of();
        }
        return values;
    }

    private Mono<Void> insertMultiValues(E extension) {
        var fields = mapping.multiValueFields();
        if (fields.isEmpty()) {
            return Mono.empty();
        }
        var name = extension.getMetadata().getName();
        return Flux.fromIterable(fields)
                .concatMap(field -> insertMultiValue(field, name, mapping.multiValue(extension, field.fieldName())))
                .then();
    }

    private Mono<Void> insertMultiValue(
            RelationalEntityMapping.MultiValueField field, String name, @Nullable Set<String> values) {
        var keys = CollectionUtils.isEmpty(values)
                ? List.<String>of()
                : values.stream().filter(StringUtils::hasText).distinct().toList();
        if (keys.isEmpty()) {
            return Mono.empty();
        }
        return Flux.fromIterable(keys)
                .concatMap(value -> databaseClient
                        .sql("INSERT INTO " + field.tableName() + " (" + field.ownerColumn() + ", "
                                + field.valueColumn() + ") VALUES (:owner, :value)")
                        .bind("owner", name)
                        .bind("value", value)
                        .fetch()
                        .rowsUpdated())
                .then();
    }

    private Mono<Void> replaceMultiValues(E extension) {
        var fields = mapping.multiValueFields();
        if (fields.isEmpty()) {
            return Mono.empty();
        }
        var name = extension.getMetadata().getName();
        return Flux.fromIterable(fields)
                .concatMap(field -> replaceMultiValue(field, name, mapping.multiValue(extension, field.fieldName())))
                .then();
    }

    private Mono<Void> replaceMultiValue(
            RelationalEntityMapping.MultiValueField field, String name, @Nullable Set<String> values) {
        var delete = databaseClient
                .sql("DELETE FROM " + field.tableName() + " WHERE " + field.ownerColumn() + " = :owner")
                .bind("owner", name)
                .fetch()
                .rowsUpdated();
        return delete.then(insertMultiValue(field, name, values));
    }

    private Mono<Void> deleteMultiValues(String name) {
        return Flux.fromIterable(mapping.multiValueFields())
                .concatMap(field -> databaseClient
                        .sql("DELETE FROM " + field.tableName() + " WHERE " + field.ownerColumn() + " = :owner")
                        .bind("owner", name)
                        .fetch()
                        .rowsUpdated())
                .then();
    }

    private Mono<Void> deleteAllMultiValues() {
        return Flux.fromIterable(mapping.multiValueFields())
                .concatMap(field -> databaseClient
                        .sql("DELETE FROM " + field.tableName())
                        .fetch()
                        .rowsUpdated())
                .then();
    }

    @Override
    public boolean isUnchanged(E oldExtension, E newExtension) {
        if (oldExtension == newExtension) {
            return true;
        }
        return metadataEqualIgnoringVersion(oldExtension.getMetadata(), newExtension.getMetadata())
                && Objects.equals(
                        mapping.extractEntityColumns(oldExtension), mapping.extractEntityColumns(newExtension));
    }

    /** Compares metadata including {@code version}, matching the JSON client's status-only check. */
    protected static boolean metadataEqualIncludingVersion(
            @Nullable MetadataOperator left, @Nullable MetadataOperator right) {
        if (left == right) {
            return true;
        }
        if (left == null || right == null) {
            return false;
        }
        return metadataEqualIgnoringVersion(left, right) && Objects.equals(left.getVersion(), right.getVersion());
    }

    private static boolean metadataEqualIgnoringVersion(
            @Nullable MetadataOperator left, @Nullable MetadataOperator right) {
        if (left == right) {
            return true;
        }
        if (left == null || right == null) {
            return false;
        }
        return Objects.equals(left.getName(), right.getName())
                && Objects.equals(left.getGenerateName(), right.getGenerateName())
                && mapsEqual(left.getLabels(), right.getLabels())
                && mapsEqual(left.getAnnotations(), right.getAnnotations())
                && Objects.equals(left.getCreationTimestamp(), right.getCreationTimestamp())
                && Objects.equals(left.getDeletionTimestamp(), right.getDeletionTimestamp())
                && setsEqual(left.getFinalizers(), right.getFinalizers());
    }

    private static boolean mapsEqual(@Nullable Map<String, String> previous, @Nullable Map<String, String> current) {
        boolean prevEmpty = CollectionUtils.isEmpty(previous);
        boolean currEmpty = CollectionUtils.isEmpty(current);
        if (prevEmpty && currEmpty) {
            return true;
        }
        if (prevEmpty || currEmpty) {
            return false;
        }
        return Objects.equals(previous, current);
    }

    private static boolean setsEqual(@Nullable Set<String> previous, @Nullable Set<String> current) {
        boolean prevEmpty = CollectionUtils.isEmpty(previous);
        boolean currEmpty = CollectionUtils.isEmpty(current);
        if (prevEmpty && currEmpty) {
            return true;
        }
        if (prevEmpty || currEmpty) {
            return false;
        }
        return Objects.equals(previous, current);
    }

    private E readEntityWithoutRelations(Readable row) {
        var metadata = new Metadata();
        metadata.setName(RowReadUtils.readString(row, RelationalEntityMapping.COL_NAME));
        metadata.setGenerateName(RowReadUtils.readString(row, RelationalEntityMapping.COL_GENERATE_NAME));
        metadata.setVersion(RowReadUtils.readLong(row, RelationalEntityMapping.COL_VERSION));
        metadata.setCreationTimestamp(RowReadUtils.readInstant(row, RelationalEntityMapping.COL_CREATION_TIMESTAMP));
        metadata.setDeletionTimestamp(RowReadUtils.readInstant(row, RelationalEntityMapping.COL_DELETION_TIMESTAMP));
        metadata.setFinalizers(
                deserializeFinalizers(RowReadUtils.readString(row, RelationalEntityMapping.COL_FINALIZERS)));
        metadata.setAnnotations(
                deserializeAnnotations(RowReadUtils.readString(row, RelationalEntityMapping.COL_ANNOTATIONS)));
        return mapping.mapRow(row, metadata);
    }

    private Mono<E> hydrateSingle(E entity) {
        var name = entity.getMetadata().getName();
        return labelStorage
                .findLabels(mapping.resourceType(), name)
                .doOnNext(labels -> {
                    if (!labels.isEmpty()) {
                        entity.getMetadata().setLabels(labels);
                    }
                })
                .thenReturn(entity);
    }

    private Flux<E> hydrateBatch(List<E> entities) {
        if (entities.isEmpty()) {
            return Flux.empty();
        }
        var names = entities.stream().map(e -> e.getMetadata().getName()).toList();
        return labelStorage
                .findLabelsByNames(mapping.resourceType(), names)
                .doOnNext(labelsByName -> {
                    for (var entity : entities) {
                        var labels = labelsByName.get(entity.getMetadata().getName());
                        if (labels != null && !labels.isEmpty()) {
                            entity.getMetadata().setLabels(new LinkedHashMap<>(labels));
                        }
                    }
                })
                .thenMany(Flux.fromIterable(entities));
    }

    private static @Nullable String serializeFinalizers(@Nullable Set<String> finalizers) {
        if (CollectionUtils.isEmpty(finalizers)) {
            return null;
        }
        return JSON_MAPPER.writeValueAsString(finalizers);
    }

    private static @Nullable Set<String> deserializeFinalizers(@Nullable String json) {
        if (!StringUtils.hasText(json)) {
            return null;
        }
        return JSON_MAPPER.readValue(json, STRING_SET_TYPE);
    }

    private static @Nullable String serializeAnnotations(@Nullable Map<String, String> annotations) {
        if (CollectionUtils.isEmpty(annotations)) {
            return null;
        }
        return JSON_MAPPER.writeValueAsString(annotations);
    }

    private static @Nullable Map<String, String> deserializeAnnotations(@Nullable String json) {
        if (!StringUtils.hasText(json)) {
            return null;
        }
        return JSON_MAPPER.readValue(json, STRING_MAP_TYPE);
    }

    private static boolean isDuplicateConstraintViolation(DataIntegrityViolationException ex) {
        var msg = ex.getMessage();
        if (msg == null) {
            return false;
        }
        var lower = msg.toLowerCase();
        return lower.contains("unique") || lower.contains("primary key") || lower.contains("duplicate");
    }

    private static String buildInsertSql(RelationalEntityMapping<?> mapping) {
        var columns = new ArrayList<String>(RelationalEntityMapping.METADATA_COLUMNS);
        mapping.entityColumns().forEach(c -> columns.add(c.columnName()));
        var placeholders = columns.stream().map(c -> ":" + c).toList();
        return "INSERT INTO " + mapping.tableName()
                + " (" + String.join(", ", columns) + ")"
                + " VALUES (" + String.join(", ", placeholders) + ")";
    }

    private static String buildUpdateSql(RelationalEntityMapping<?> mapping) {
        var setClauses = new ArrayList<String>();
        for (var col : RelationalEntityMapping.METADATA_COLUMNS) {
            if (!RelationalEntityMapping.COL_NAME.equals(col)) {
                setClauses.add(col + " = :" + col);
            }
        }
        for (var colSpec : mapping.entityColumns()) {
            setClauses.add(colSpec.columnName() + " = :" + colSpec.columnName());
        }
        return "UPDATE " + mapping.tableName()
                + " SET " + String.join(", ", setClauses)
                + " WHERE " + RelationalEntityMapping.COL_NAME + " = :" + RelationalEntityMapping.COL_NAME
                + " AND " + RelationalEntityMapping.COL_VERSION + " = :expected_version";
    }

    private static String buildFetchByNameSql(RelationalEntityMapping<?> mapping) {
        var columns = new ArrayList<String>(RelationalEntityMapping.METADATA_COLUMNS);
        mapping.entityColumns().forEach(c -> columns.add(c.columnName()));
        return "SELECT " + String.join(", ", columns)
                + " FROM " + mapping.tableName()
                + " WHERE " + RelationalEntityMapping.COL_NAME + " = :" + RelationalEntityMapping.COL_NAME;
    }
}
