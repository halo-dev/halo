package run.halo.app.extension.storage;

import java.util.Collection;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;

/**
 * Pluggable strategy for storing and querying {@code metadata.labels} of relational-backed extensions.
 *
 * <p>Default implementation uses a shared {@code extension_labels} table ({@link SharedTableLabelStorage}), while
 * high-volume models may opt into a dedicated per-entity label table using the same contract.
 */
public interface LabelStorageStrategy {

    /** Inserts labels for a newly created resource without issuing a redundant delete. */
    default Mono<Void> insertLabels(String resourceType, String resourceName, @Nullable Map<String, String> labels) {
        return replaceLabels(resourceType, resourceName, labels);
    }

    /** Replaces all labels for the given resource within the caller's active transaction. */
    Mono<Void> replaceLabels(String resourceType, String resourceName, @Nullable Map<String, String> labels);

    /** Deletes all labels for the given resource. */
    Mono<Void> deleteLabels(String resourceType, String resourceName);

    /** Deletes all labels belonging to the given resource type (used on restore truncation). */
    Mono<Void> deleteAllByResourceType(String resourceType);

    /** Loads all labels for a single resource. */
    Mono<Map<String, String>> findLabels(String resourceType, String resourceName);

    /** Batch-loads labels for multiple resource names in a single SQL query (avoiding N+1). */
    Mono<Map<String, Map<String, String>>> findLabelsByNames(String resourceType, Collection<String> resourceNames);

    /** Renders a SQL predicate for {@code labelKey} existence ({@code EXISTS}). */
    String renderLabelExists(String resourceType, String ownerNameExpr, String labelKey, SqlBindings bindings);

    /** Renders a SQL predicate for {@code labelKey} non-existence ({@code NOT EXISTS}). */
    String renderLabelNotExists(String resourceType, String ownerNameExpr, String labelKey, SqlBindings bindings);

    /** Renders a SQL predicate for {@code labelKey = labelValue}. */
    String renderLabelEquals(
            String resourceType, String ownerNameExpr, String labelKey, String labelValue, SqlBindings bindings);

    /**
     * Renders a SQL predicate for {@code labelKey <> labelValue} (matches entities without matching key/value pair).
     */
    String renderLabelNotEquals(
            String resourceType, String ownerNameExpr, String labelKey, String labelValue, SqlBindings bindings);

    /** Renders a SQL predicate for {@code labelKey IN (labelValues)}. */
    String renderLabelIn(
            String resourceType,
            String ownerNameExpr,
            String labelKey,
            Collection<String> labelValues,
            SqlBindings bindings);

    /** Renders a SQL predicate for {@code labelKey NOT IN (labelValues)}. */
    String renderLabelNotIn(
            String resourceType,
            String ownerNameExpr,
            String labelKey,
            Collection<String> labelValues,
            SqlBindings bindings);
}
