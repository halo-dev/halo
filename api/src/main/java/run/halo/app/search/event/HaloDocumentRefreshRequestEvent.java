package run.halo.app.search.event;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import org.springframework.context.ApplicationEvent;
import run.halo.app.extension.Ref;
import run.halo.app.plugin.SharedEvent;

/**
 * Requests an incremental search-index refresh for specific resources identified by {@link Ref}, avoiding a full index
 * rebuild when only a subset of resources or their translations changed.
 *
 * <p>Refresh only reindexes documents returned by {@link run.halo.app.search.HaloDocumentsProvider#fetchByRef(Ref)}.
 * When no provider returns a document for a {@link Ref} (for example, after a resource has been deleted), existing
 * index entries are neither modified nor removed; publish {@link HaloDocumentDeleteRequestEvent} to delete stale
 * documents from the search index.
 *
 * <pre>{@code
 * eventPublisher.publishEvent(new HaloDocumentRefreshRequestEvent(this, List.of(Ref.of(post)), true));
 * }</pre>
 *
 * @see run.halo.app.search.HaloDocumentsProvider#fetchByRef(Ref)
 * @see HaloDocumentDeleteRequestEvent
 * @since 2.28.0
 */
@SharedEvent
public class HaloDocumentRefreshRequestEvent extends ApplicationEvent {

    private final Set<Ref> refs;

    private final boolean localizedOnly;

    /**
     * Creates a refresh request that applies to any enabled search engine.
     *
     * @param source event source
     * @param refs resources to reindex incrementally
     */
    public HaloDocumentRefreshRequestEvent(Object source, Collection<Ref> refs) {
        this(source, refs, false);
    }

    /**
     * Creates a refresh request for the supplied resource references.
     *
     * @param source event source
     * @param refs non-null collection of resource identities to reindex incrementally
     * @param localizedOnly when true, skips refresh if the enabled search engine does not support localized documents
     */
    public HaloDocumentRefreshRequestEvent(Object source, Collection<Ref> refs, boolean localizedOnly) {
        super(source);
        Objects.requireNonNull(refs, "Resource references must not be null");
        var copy = new LinkedHashSet<Ref>();
        for (var ref : refs) {
            if (ref != null) {
                copy.add(copyRef(ref));
            }
        }
        this.refs = Set.copyOf(copy);
        this.localizedOnly = localizedOnly;
    }

    /**
     * Gets an immutable set of defensive copies of the resource identities to refresh.
     *
     * @return resource references
     */
    public Set<Ref> getRefs() {
        var copy = new LinkedHashSet<Ref>(refs.size());
        for (var ref : refs) {
            copy.add(copyRef(ref));
        }
        return Collections.unmodifiableSet(copy);
    }

    private static Ref copyRef(Ref source) {
        var copy = new Ref();
        copy.setGroup(source.getGroup());
        copy.setVersion(source.getVersion());
        copy.setKind(source.getKind());
        copy.setName(source.getName());
        return copy;
    }

    /**
     * Returns whether this refresh should run only when the active search engine supports localized documents.
     *
     * @return true when restricted to locale-aware search engines
     */
    public boolean isLocalizedOnly() {
        return localizedOnly;
    }
}
