package run.halo.app.localization;

import java.time.Instant;
import org.jspecify.annotations.Nullable;
import org.pf4j.ExtensionPoint;
import reactor.core.publisher.Mono;
import run.halo.app.extension.GroupVersionKind;
import run.halo.app.extension.ListResult;
import run.halo.app.extension.PageRequest;
import run.halo.app.extension.Ref;

/**
 * Read-only data adapter for non-Extension resources stored outside Halo's Extension store (such as custom R2DBC
 * tables).
 *
 * <p>This is a {@code MULTI_INSTANCE} extension point. Resource owners implement it to let localization plugins list
 * and read detached, publicly eligible display records by {@link #resourceKind()} without coupling Halo Core to
 * field-mapping schemas. Field mappings are declared separately in the localization plugin's manifest or extension.
 *
 * <p>Implementations must enforce read authorization and public eligibility (excluding drafts, private records, and
 * operational data), perform non-blocking reads, and return detached DTOs rather than managed persistence entities.
 *
 * <pre>{@code
 * @Component
 * public class ProductDataSource implements LocalizableDataSource<ProductResponse> {
 *     public static final GroupVersionKind PRODUCT_GVK =
 *             new GroupVersionKind("ecommerce.halo.run", "v1alpha1", "Product");
 *
 *     @Override
 *     public GroupVersionKind resourceKind() {
 *         return PRODUCT_GVK;
 *     }
 *
 *     @Override
 *     public String recordId(ProductResponse record) {
 *         return String.valueOf(record.id());
 *     }
 *     // ... fetch(id) and list(page)
 * }
 * }</pre>
 *
 * @param <T> detached display DTO type
 * @see ResourcePresentationService#presentObjects(java.util.List, java.util.function.Function)
 * @see LocalizableResourceChangedEvent
 * @since 2.28.0
 */
public interface LocalizableDataSource<T> extends ExtensionPoint {

    /**
     * Gets the logical group, version, and kind identifying this non-Extension resource type.
     *
     * <p>The returned value must match the {@link Ref} produced when presenting objects through
     * {@link ResourcePresentationService#presentObjects(java.util.List, java.util.function.Function)} and when
     * publishing {@link LocalizableResourceChangedEvent}.
     *
     * @return non-null logical resource kind
     */
    GroupVersionKind resourceKind();

    /**
     * Extracts the stable identifier of a record, never derived from a translated title or URL.
     *
     * @param record detached display record
     * @return non-blank stable record identifier
     */
    String recordId(T record);

    /**
     * Loads a fresh, publicly eligible detached record by identifier.
     *
     * @param id stable record identifier
     * @return detached display record, or empty when absent or not publicly readable
     */
    Mono<T> fetch(String id);

    /**
     * Lists a page of publicly eligible detached records in source order.
     *
     * @param page pagination request
     * @return page of detached display records with source totals
     */
    Mono<ListResult<T>> list(PageRequest page);

    /**
     * Gets the original source-language public permalink of a record, or an empty string if it has no public page.
     *
     * @param record detached display record
     * @return source public URL, or empty string
     */
    default String permalink(T record) {
        return "";
    }

    /**
     * Gets an optional source revision string used for translation freshness checks.
     *
     * @param record detached display record
     * @return revision string, or empty string when unused
     */
    default String revision(T record) {
        return "";
    }

    /**
     * Gets an optional last-modified timestamp for catalog ordering and sitemap {@code lastmod}.
     *
     * @param record detached display record
     * @return last-modified timestamp, or null when unavailable
     */
    default @Nullable Instant updatedAt(T record) {
        return null;
    }

    /**
     * Determines whether a publicly readable record may appear in search indexes, sitemaps, and {@code hreflang}
     * alternates.
     *
     * @param record detached display record
     * @return true when public discovery surfaces may include the record
     */
    default boolean indexable(T record) {
        return true;
    }
}
