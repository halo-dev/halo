package run.halo.app.extension.storage;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Default {@link LabelStorageStrategy} backed by the shared {@code extension_labels} table.
 *
 * <p>All SQL predicates use {@code EXISTS} / {@code NOT EXISTS} subqueries over indexed columns so queries remain
 * duplicate-free and portable across H2, MySQL, MariaDB, and PostgreSQL.
 */
@Component
public class SharedTableLabelStorage implements LabelStorageStrategy {

    public static final String DEFAULT_TABLE_NAME = "extension_labels";

    private static final int IN_BATCH_SIZE = 500;

    private final DatabaseClient databaseClient;

    private final String tableName;

    @Autowired
    public SharedTableLabelStorage(DatabaseClient databaseClient) {
        this(databaseClient, DEFAULT_TABLE_NAME);
    }

    public SharedTableLabelStorage(DatabaseClient databaseClient, String tableName) {
        this.databaseClient = databaseClient;
        this.tableName = tableName;
    }

    @Override
    public Mono<Void> insertLabels(String resourceType, String resourceName, @Nullable Map<String, String> labels) {
        if (CollectionUtils.isEmpty(labels)) {
            return Mono.empty();
        }
        var insertSql = "INSERT INTO " + tableName
                + " (resource_type, resource_name, label_key, label_value)"
                + " VALUES (:resourceType, :resourceName, :labelKey, :labelValue)";
        return Flux.fromIterable(labels.entrySet())
                .concatMap(entry -> databaseClient
                        .sql(insertSql)
                        .bind("resourceType", resourceType)
                        .bind("resourceName", resourceName)
                        .bind("labelKey", Objects.requireNonNull(entry.getKey(), "Label key must not be null"))
                        .bind("labelValue", entry.getValue() == null ? "" : entry.getValue())
                        .fetch()
                        .rowsUpdated())
                .then();
    }

    @Override
    public Mono<Void> replaceLabels(String resourceType, String resourceName, @Nullable Map<String, String> labels) {
        var deleteMono = deleteLabels(resourceType, resourceName);
        if (CollectionUtils.isEmpty(labels)) {
            return deleteMono;
        }
        return deleteMono.then(insertLabels(resourceType, resourceName, labels));
    }

    @Override
    public Mono<Void> deleteLabels(String resourceType, String resourceName) {
        var sql = "DELETE FROM " + tableName + " WHERE resource_type = :resourceType AND resource_name = :resourceName";
        return databaseClient
                .sql(sql)
                .bind("resourceType", resourceType)
                .bind("resourceName", resourceName)
                .fetch()
                .rowsUpdated()
                .then();
    }

    @Override
    public Mono<Void> deleteAllByResourceType(String resourceType) {
        var sql = "DELETE FROM " + tableName + " WHERE resource_type = :resourceType";
        return databaseClient
                .sql(sql)
                .bind("resourceType", resourceType)
                .fetch()
                .rowsUpdated()
                .then();
    }

    @Override
    public Mono<Map<String, String>> findLabels(String resourceType, String resourceName) {
        var sql = "SELECT label_key, label_value FROM " + tableName
                + " WHERE resource_type = :resourceType AND resource_name = :resourceName"
                + " ORDER BY label_key ASC";
        return databaseClient
                .sql(sql)
                .bind("resourceType", resourceType)
                .bind("resourceName", resourceName)
                .map(row -> Map.entry(
                        Objects.requireNonNull(RowReadUtils.readString(row, "label_key")),
                        Objects.requireNonNullElse(RowReadUtils.readString(row, "label_value"), "")))
                .all()
                .collect(LinkedHashMap::new, (map, entry) -> map.put(entry.getKey(), entry.getValue()));
    }

    @Override
    public Mono<Map<String, Map<String, String>>> findLabelsByNames(
            String resourceType, Collection<String> resourceNames) {
        if (CollectionUtils.isEmpty(resourceNames)) {
            return Mono.just(Map.of());
        }
        return Flux.fromIterable(resourceNames)
                .distinct()
                .buffer(IN_BATCH_SIZE)
                .concatMap(batch -> {
                    var bindings = new SqlBindings();
                    var rtParam = bindings.add(resourceType);
                    var namesParams = bindings.addAll(batch);
                    var sql = "SELECT resource_name, label_key, label_value FROM " + tableName
                            + " WHERE resource_type = " + rtParam
                            + " AND resource_name IN (" + namesParams + ")"
                            + " ORDER BY resource_name ASC, label_key ASC";
                    return bindings.bindTo(databaseClient.sql(sql))
                            .map(row -> new LabelRow(
                                    Objects.requireNonNull(RowReadUtils.readString(row, "resource_name")),
                                    Objects.requireNonNull(RowReadUtils.readString(row, "label_key")),
                                    Objects.requireNonNullElse(RowReadUtils.readString(row, "label_value"), "")))
                            .all();
                })
                .collect(
                        LinkedHashMap::new,
                        (map, row) -> map.computeIfAbsent(row.resourceName(), ignored -> new LinkedHashMap<>())
                                .put(row.labelKey(), row.labelValue()));
    }

    @Override
    public String renderLabelExists(String resourceType, String ownerNameExpr, String labelKey, SqlBindings bindings) {
        var rt = bindings.add(resourceType);
        var key = bindings.add(labelKey);
        return "EXISTS (SELECT 1 FROM " + tableName + " l WHERE l.resource_type = " + rt
                + " AND l.resource_name = " + ownerNameExpr
                + " AND l.label_key = " + key + ")";
    }

    @Override
    public String renderLabelNotExists(
            String resourceType, String ownerNameExpr, String labelKey, SqlBindings bindings) {
        return "NOT " + renderLabelExists(resourceType, ownerNameExpr, labelKey, bindings);
    }

    @Override
    public String renderLabelEquals(
            String resourceType, String ownerNameExpr, String labelKey, String labelValue, SqlBindings bindings) {
        var rt = bindings.add(resourceType);
        var key = bindings.add(labelKey);
        var val = bindings.add(labelValue == null ? "" : labelValue);
        return "EXISTS (SELECT 1 FROM " + tableName + " l WHERE l.resource_type = " + rt
                + " AND l.resource_name = " + ownerNameExpr
                + " AND l.label_key = " + key
                + " AND l.label_value = " + val + ")";
    }

    @Override
    public String renderLabelNotEquals(
            String resourceType, String ownerNameExpr, String labelKey, String labelValue, SqlBindings bindings) {
        return "NOT " + renderLabelEquals(resourceType, ownerNameExpr, labelKey, labelValue, bindings);
    }

    @Override
    public String renderLabelIn(
            String resourceType,
            String ownerNameExpr,
            String labelKey,
            Collection<String> labelValues,
            SqlBindings bindings) {
        if (CollectionUtils.isEmpty(labelValues)) {
            return "1 = 0";
        }
        var rt = bindings.add(resourceType);
        var key = bindings.add(labelKey);
        var vals = bindings.addAll(
                labelValues.stream().map(v -> v == null ? "" : v).distinct().toList());
        return "EXISTS (SELECT 1 FROM " + tableName + " l WHERE l.resource_type = " + rt
                + " AND l.resource_name = " + ownerNameExpr
                + " AND l.label_key = " + key
                + " AND l.label_value IN (" + vals + "))";
    }

    @Override
    public String renderLabelNotIn(
            String resourceType,
            String ownerNameExpr,
            String labelKey,
            Collection<String> labelValues,
            SqlBindings bindings) {
        if (CollectionUtils.isEmpty(labelValues)) {
            return "1 = 0";
        }
        var rt = bindings.add(resourceType);
        var key = bindings.add(labelKey);
        var vals = bindings.addAll(
                labelValues.stream().map(v -> v == null ? "" : v).distinct().toList());
        return "EXISTS (SELECT 1 FROM " + tableName + " l WHERE l.resource_type = " + rt
                + " AND l.resource_name = " + ownerNameExpr
                + " AND l.label_key = " + key
                + " AND l.label_value NOT IN (" + vals + "))";
    }

    private record LabelRow(String resourceName, String labelKey, String labelValue) {}
}
