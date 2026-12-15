package run.halo.app.search;

import org.pf4j.ExtensionPoint;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import run.halo.app.extension.Ref;

/**
 * Halo documents provider. This interface is used to rebuild and refresh the search index.
 *
 * @author johnniang
 */
public interface HaloDocumentsProvider extends ExtensionPoint {

    /**
     * Fetch all halo documents.
     *
     * <p>Providers should set {@link HaloDocument#getResourceRef()} so localized variant providers and incremental
     * refresh handlers can identify the source without inferring a resource type from {@link HaloDocument#getType()}.
     *
     * @return all halo documents
     */
    Flux<HaloDocument> fetchAll();

    /**
     * Fetches a single source document by its stable {@link Ref} identity for incremental index refresh.
     *
     * <p>Implementations that do not own the requested {@link Ref} or cannot locate an active source document return an
     * empty publisher. Returning empty does not delete existing index entries during a refresh; callers removing a
     * resource from search should publish {@link run.halo.app.search.event.HaloDocumentDeleteRequestEvent}. The default
     * returns empty, preserving compatibility with existing providers.
     *
     * @param ref stable resource identity
     * @return matching source document, or empty when not owned or unavailable
     * @since 2.28.0
     */
    default Mono<HaloDocument> fetchByRef(Ref ref) {
        return Mono.empty();
    }

    /**
     * Get type of documents.
     *
     * @return type of documents
     */
    String getType();
}
