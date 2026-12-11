package run.halo.app.search.event;

import org.springframework.context.ApplicationEvent;
import run.halo.app.plugin.SharedEvent;

/**
 * Requests a full rebuild of the search index.
 *
 * <p>When {@link #isLocalizedOnly()} is {@code true}, the rebuild runs only if the enabled search engine supports
 * localized documents.
 */
@SharedEvent
public class HaloDocumentRebuildRequestEvent extends ApplicationEvent {

    private final boolean localizedOnly;

    public HaloDocumentRebuildRequestEvent(Object source) {
        this(source, false);
    }

    /**
     * Creates a rebuild request.
     *
     * @param source event source
     * @param localizedOnly when true, rebuilds only if the active search engine supports localized documents
     * @since 2.28.0
     */
    public HaloDocumentRebuildRequestEvent(Object source, boolean localizedOnly) {
        super(source);
        this.localizedOnly = localizedOnly;
    }

    /**
     * Returns whether this rebuild should be skipped when the enabled search engine does not support localized
     * documents.
     *
     * @return true when only locale-aware search engines should rebuild
     * @since 2.28.0
     */
    public boolean isLocalizedOnly() {
        return localizedOnly;
    }
}
