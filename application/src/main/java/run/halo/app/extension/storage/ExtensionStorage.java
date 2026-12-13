package run.halo.app.extension.storage;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;
import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.Sort;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import run.halo.app.extension.Extension;
import run.halo.app.extension.ListOptions;
import run.halo.app.extension.ListResult;
import run.halo.app.extension.PageRequest;

/**
 * Storage backend abstraction for a specific {@link Extension} type.
 *
 * <p>Implementations backed by dedicated relational tables return {@code false} from {@link #usesInMemoryIndex()},
 * bypassing both the single-table {@code extensions} store and Halo's in-memory index engine.
 *
 * @param <E> the extension type
 */
public interface ExtensionStorage<E extends Extension> {

    /** Returns the concrete extension class handled by this storage. */
    Class<E> extensionType();

    /**
     * Returns whether this storage relies on Halo's in-memory index engine. Relational table storages must return
     * {@code false}.
     */
    default boolean usesInMemoryIndex() {
        return false;
    }

    Mono<E> fetch(String name);

    Mono<E> create(E extension);

    Mono<E> update(E extension);

    /**
     * Updates an extension when the previously persisted state is already known, allowing implementations to skip
     * unnecessary relation writes (such as unchanged {@code metadata.labels}).
     */
    default Mono<E> update(@Nullable E previous, E extension) {
        return update(extension);
    }

    /**
     * Persists a soft delete ({@code metadata.deletionTimestamp} set). Implementations may skip rewriting unchanged
     * labels while still synchronizing any entity columns or derived multi-value projections mutated by the caller.
     */
    default Mono<E> softDelete(E extension) {
        return update(extension);
    }

    /** Permanently removes the extension row and its labels during garbage collection. */
    Mono<Void> hardDelete(String name, @Nullable Long version);

    Flux<E> list(@Nullable Predicate<E> predicate, @Nullable Comparator<E> comparator);

    Flux<E> listAll(@Nullable ListOptions options, @Nullable Sort sort);

    Flux<String> listAllNames(@Nullable ListOptions options, @Nullable Sort sort);

    Flux<String> listTopNames(@Nullable ListOptions options, @Nullable Sort sort, int topN);

    Mono<ListResult<E>> listBy(@Nullable ListOptions options, PageRequest page);

    Mono<ListResult<String>> listNamesBy(@Nullable ListOptions options, PageRequest page);

    Mono<Long> countBy(@Nullable ListOptions options);

    /** Returns {@code true} when {@code newExtension} has no persisted changes compared to {@code oldExtension}. */
    default boolean isUnchanged(E oldExtension, E newExtension) {
        return Objects.equals(oldExtension, newExtension);
    }

    /** Returns {@code true} when only the {@code status} subresource changed, so update watchers may be skipped. */
    default boolean isOnlyStatusChanged(E oldExtension, E newExtension) {
        return false;
    }

    /** Streams all stored extensions for full backup export. */
    Flux<E> exportAll();

    /** Clears all rows, including labels, prior to backup restoration. */
    Mono<Void> truncateAll();

    /**
     * Idempotently imports a batch of extensions preserving their persisted metadata ({@code version}, timestamps,
     * finalizers, annotations, labels). Used by both historical data migration and backup restore.
     */
    Mono<Void> importBatch(List<E> extensions);
}
