package run.halo.app.extension.storage;

import io.r2dbc.spi.Readable;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;
import reactor.core.publisher.Mono;
import run.halo.app.extension.Extension;
import run.halo.app.extension.ExtensionStoreUtil;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.Scheme;

/**
 * Declarative relational mapping for a migrated {@link Extension} type.
 *
 * <p>Standard metadata columns ({@code name}, {@code generate_name}, {@code version}, {@code creation_timestamp},
 * {@code deletion_timestamp}, {@code finalizers}, {@code annotations}) and built-in metadata field mappings
 * ({@code metadata.name}, {@code metadata.creationTimestamp}, {@code metadata.deletionTimestamp}) are managed
 * automatically by {@link RelationalExtensionStorage}; concrete models only declare their own table, entity columns,
 * queryable fields, and row/column conversion.
 *
 * @param <E> the extension type
 */
public interface RelationalEntityMapping<E extends Extension> {

    String COL_NAME = "name";
    String COL_GENERATE_NAME = "generate_name";
    String COL_VERSION = "version";
    String COL_CREATION_TIMESTAMP = "creation_timestamp";
    String COL_DELETION_TIMESTAMP = "deletion_timestamp";
    String COL_FINALIZERS = "finalizers";
    String COL_ANNOTATIONS = "annotations";

    List<String> METADATA_COLUMNS = List.of(
            COL_NAME,
            COL_GENERATE_NAME,
            COL_VERSION,
            COL_CREATION_TIMESTAMP,
            COL_DELETION_TIMESTAMP,
            COL_FINALIZERS,
            COL_ANNOTATIONS);

    /** Returns the extension Java type. */
    Class<E> extensionType();

    /** Returns the main relational table name (e.g. {@code remember_me_tokens}). */
    String tableName();

    /**
     * Returns the stable resource type key used in {@code extension_labels} and {@code extension_storage_migrations}.
     * Defaults to the canonical store prefix (e.g. {@code /registry/security.halo.run/remembermetokens}).
     */
    default String resourceType() {
        return ExtensionStoreUtil.buildStoreNamePrefix(Scheme.buildFromType(extensionType()));
    }

    /** Returns the ordered list of entity-specific (non-metadata) column definitions. */
    List<ColumnSpec> entityColumns();

    /** Returns queryable field mappings for entity-specific fields (excluding built-in metadata fields). */
    Map<String, FieldMapping> entityFieldMappings();

    /** Extracts entity-specific column values (keys must match {@link ColumnSpec#columnName()}). */
    Map<String, @Nullable Object> extractEntityColumns(E extension);

    /** Maps a database row + already-populated {@link Metadata} into an extension instance. */
    E mapRow(Readable row, Metadata metadata);

    /** Optional hook to replace child-table rows during create/update/import within the active transaction. */
    default Mono<Void> syncChildTables(E extension) {
        return Mono.empty();
    }

    /** Optional hook to delete child-table rows during {@code hardDelete} within the active transaction. */
    default Mono<Void> deleteChildTables(String name) {
        return Mono.empty();
    }

    /** Optional hook to truncate child-table rows during backup restore. */
    default Mono<Void> truncateChildTables() {
        return Mono.empty();
    }

    /** Optional hook to batch-populate child-table data onto loaded entities (avoiding N+1). */
    default Mono<Void> populateChildTables(List<E> entities) {
        return Mono.empty();
    }

    /** Returns all queryable field mappings including the built-in metadata fields. */
    default Map<String, FieldMapping> allFieldMappings() {
        var mappings = new LinkedHashMap<String, FieldMapping>();
        mappings.put("metadata.name", new FieldMapping.ColumnField("metadata.name", COL_NAME, String.class, false));
        mappings.put(
                "metadata.creationTimestamp",
                new FieldMapping.ColumnField(
                        "metadata.creationTimestamp", COL_CREATION_TIMESTAMP, Instant.class, false));
        mappings.put(
                "metadata.deletionTimestamp",
                new FieldMapping.ColumnField(
                        "metadata.deletionTimestamp", COL_DELETION_TIMESTAMP, Instant.class, true));
        mappings.putAll(entityFieldMappings());
        return Collections.unmodifiableMap(mappings);
    }

    /** Describes one entity-specific column on the main table. */
    record ColumnSpec(String columnName, Class<?> javaType) {
        public ColumnSpec {
            Assert.hasText(columnName, "columnName must not be blank");
            Assert.notNull(javaType, "javaType must not be null");
        }
    }

    /** Convenience helper to build field mapping maps cleanly. */
    final class FieldMappingsBuilder {
        private final Map<String, FieldMapping> map = new LinkedHashMap<>();

        public FieldMappingsBuilder column(String fieldName, String columnName, Class<?> valueType, boolean nullable) {
            return add(new FieldMapping.ColumnField(fieldName, columnName, valueType, nullable));
        }

        public FieldMappingsBuilder column(
                String fieldName,
                String columnName,
                Class<?> valueType,
                boolean nullable,
                UnaryOperator<Object> normalizer) {
            return add(new FieldMapping.ColumnField(fieldName, columnName, valueType, nullable, normalizer));
        }

        public FieldMappingsBuilder multiValue(
                String fieldName, String joinTable, String ownerColumn, String valueColumn, Class<?> valueType) {
            return add(
                    new FieldMapping.MultiValueTableField(fieldName, joinTable, ownerColumn, valueColumn, valueType));
        }

        public FieldMappingsBuilder computed(
                String fieldName, FieldMapping.ComputedField.PredicateRenderer predicateRenderer) {
            return add(new FieldMapping.ComputedField(fieldName, predicateRenderer, null));
        }

        public FieldMappingsBuilder add(FieldMapping mapping) {
            map.put(mapping.fieldName(), mapping);
            return this;
        }

        public Map<String, FieldMapping> build() {
            return Collections.unmodifiableMap(map);
        }
    }

    static FieldMappingsBuilder fieldMappings() {
        return new FieldMappingsBuilder();
    }
}
