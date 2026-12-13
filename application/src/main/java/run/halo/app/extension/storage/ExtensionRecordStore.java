package run.halo.app.extension.storage;

import java.util.List;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import run.halo.app.extension.Extension;
import run.halo.app.extension.store.ExtensionStore;

/**
 * Store operations that cover both the JSON {@code extensions} table and dedicated relational tables.
 *
 * <p>Garbage collection and backup call this port so they do not branch on {@link ExtensionStorageRegistry}.
 */
public interface ExtensionRecordStore {

    /** Permanently deletes one extension and, when it still uses the in-memory index, drops that index entry. */
    Mono<Void> hardDelete(Extension extension);

    /** Streams every stored extension as an {@link ExtensionStore}, legacy rows first. */
    Flux<ExtensionStore> exportAll(int fetchSize);

    /** Deletes every legacy row and every relational table row, including labels. */
    Mono<Void> truncateAll();

    /** Imports a batch of extension stores, sending each record to its relational table or the legacy table. */
    Mono<Void> importBatch(List<ExtensionStore> stores);
}
