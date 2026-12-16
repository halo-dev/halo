package run.halo.app.extension.index;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.ConcurrentNavigableMap;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.util.Assert;
import org.springframework.util.CollectionUtils;
import run.halo.app.extension.Extension;

/**
 * Multi-value index implementation.
 *
 * @param <E> the extension type
 * @param <K> the key type
 * @author johnniang
 * @since 2.22.0
 */
@Slf4j
class MultiValueIndex<E extends Extension, K extends Comparable<K>>
        implements ValueIndexQuery<K>, Index<E, K>, SortableIndex, SnapshotIndex {

    private final ConcurrentNavigableMap<K, Set<String>> index;

    private final ConcurrentMap<String, Set<K>> invertedIndex;

    private final Set<String> nullKeyValues;

    private final MultiValueIndexSpec<E, K> spec;

    public MultiValueIndex(MultiValueIndexSpec<E, K> spec) {
        this.spec = spec;
        this.index = new ConcurrentSkipListMap<>(Comparator.naturalOrder());
        this.invertedIndex = new ConcurrentHashMap<>();
        this.nullKeyValues = ConcurrentHashMap.newKeySet();
    }

    @Override
    public void close() throws IOException {
        this.index.clear();
        this.invertedIndex.clear();
        this.nullKeyValues.clear();
    }

    @Override
    public String getName() {
        return spec.getName();
    }

    @Override
    public Class<K> getKeyType() {
        return spec.getKeyType();
    }

    @Override
    public boolean isUnique() {
        return spec.isUnique();
    }

    @Override
    public IndexSnapshot dump() {
        var entries = index.entrySet().stream()
                .map(e -> new IndexSnapshot.Entry(List.of(IndexKeyCodec.encode(e.getKey())), List.copyOf(e.getValue())))
                .toList();
        return new IndexSnapshot(
                getName(), getFingerprint(), getKeyType().getName(), entries, List.copyOf(nullKeyValues));
    }

    @Override
    public void restore(IndexSnapshot snapshot) {
        restoreSnapshot(snapshot, new PrimaryKeyPool());
    }

    @Override
    public void restoreSnapshot(IndexSnapshot snapshot, PrimaryKeyPool primaryKeys) {
        var keysByPrimaryKey = new HashMap<String, List<K>>();
        for (var entry : snapshot.entries()) {
            K key = IndexKeyCodec.decode(getKeyType(), entry.keyParts().getFirst());
            var bucket = ConcurrentHashMap.<String>newKeySet();
            for (var primaryKey : entry.primaryKeys()) {
                var canonical = primaryKeys.canonicalize(primaryKey);
                bucket.add(canonical);
                keysByPrimaryKey
                        .computeIfAbsent(canonical, ignored -> new ArrayList<>(2))
                        .add(key);
            }
            index.put(key, bucket);
        }
        keysByPrimaryKey.forEach((primaryKey, keys) -> invertedIndex.put(primaryKey, CompactSets.of(keys)));
        snapshot.nullKeys().forEach(primaryKey -> nullKeyValues.add(primaryKeys.canonicalize(primaryKey)));
    }

    @Override
    public void writeSnapshot(IndexSnapshotCodec.Writer writer) throws IOException {
        writer.writeInt(nullKeyValues.size());
        for (var primaryKey : nullKeyValues) {
            writer.writeString(primaryKey);
        }
        writer.writeInt(index.size());
        for (var entry : index.entrySet()) {
            writer.writeInt(1);
            writer.writeString(IndexKeyCodec.encode(entry.getKey()));
            var primaryKeys = entry.getValue();
            writer.writeInt(primaryKeys.size());
            for (var primaryKey : primaryKeys) {
                writer.writeString(primaryKey);
            }
        }
    }

    @Override
    public String snapshotKeyType() {
        return getKeyType().getName();
    }

    @Override
    public void restoreSnapshot(IndexSnapshotCodec.Reader reader, PrimaryKeyPool primaryKeys) {
        var nullKeyCount = reader.readCount();
        for (var i = 0; i < nullKeyCount; i++) {
            nullKeyValues.add(primaryKeys.canonicalize(reader.readString()));
        }
        var keysByPrimaryKey = new HashMap<String, List<K>>();
        var entryCount = reader.readCount();
        for (var i = 0; i < entryCount; i++) {
            var partCount = reader.readCount();
            if (partCount != 1) {
                throw new IndexSnapshotCorruptedException("Invalid key part count: " + partCount);
            }
            K key = IndexKeyCodec.decode(getKeyType(), reader.readString());
            var primaryKeyCount = reader.readCount();
            var bucket = ConcurrentHashMap.<String>newKeySet();
            for (var j = 0; j < primaryKeyCount; j++) {
                var primaryKey = primaryKeys.canonicalize(reader.readString());
                bucket.add(primaryKey);
                keysByPrimaryKey
                        .computeIfAbsent(primaryKey, ignored -> new ArrayList<>(2))
                        .add(key);
            }
            index.put(key, bucket);
        }
        keysByPrimaryKey.forEach((primaryKey, keys) -> invertedIndex.put(primaryKey, CompactSets.of(keys)));
    }

    @Override
    public String getFingerprint() {
        return IndexFingerprints.fingerprint(spec);
    }

    @Override
    public TransactionalOperation prepareInsert(E extension) {
        var keys = spec.getValues(extension);
        return new UpsertTransactionalOperation(extension.getMetadata().getName(), keys);
    }

    @Override
    public TransactionalOperation prepareUpdate(E extension) {
        // find old state
        var newKeys = spec.getValues(extension);
        var primaryKey = extension.getMetadata().getName();
        return new UpsertTransactionalOperation(primaryKey, newKeys);
    }

    @Override
    public TransactionalOperation prepareDelete(String primaryKey) {
        return new DeleteTransactionalOperation(primaryKey);
    }

    /**
     * Get the keys associated with the given primary key.
     *
     * @param primaryKey the primary key
     * @return the associated keys, or an empty set if the primary key does not exist
     */
    Set<K> getKeys(String primaryKey) {
        return Collections.unmodifiableSet(invertedIndex.getOrDefault(primaryKey, Set.of()));
    }

    /** A deterministic representative, independent of the set's iteration order. */
    K getSortKey(String primaryKey) {
        var keys = getKeys(primaryKey);
        return CollectionUtils.isEmpty(keys) ? null : Collections.min(keys);
    }

    @Override
    public Set<String> between(K fromKey, boolean fromInclusive, K toKey, boolean toInclusive) {
        throw new UnsupportedOperationException("Multi-value index does not support between operation");
    }

    @Override
    public Stream<String> sortedStream(Set<String> candidates, boolean descending, Comparator<String> tieBreaker) {
        // How many buckets a candidate belongs to is not tracked cheaply, so group the candidates by key instead of
        // walking the index.
        return SortedCandidates.order(candidates, index, this::getSortKey, Long.MAX_VALUE, descending, tieBreaker);
    }

    @Override
    public Set<String> notBetween(K fromKey, boolean fromInclusive, K toKey, boolean toInclusive) {
        throw new UnsupportedOperationException("Multi-value index does not support notBetween operation");
    }

    @Override
    public Set<String> notBetween(
            Set<String> candidates, K fromKey, boolean fromInclusive, K toKey, boolean toInclusive) {
        throw new UnsupportedOperationException("Multi-value index does not support notBetween operation");
    }

    @Override
    public Set<String> in(Collection<K> keys) {
        if (CollectionUtils.isEmpty(keys)) {
            return new HashSet<>();
        }
        return keys.stream()
                .distinct()
                .map(index::get)
                .filter(Objects::nonNull)
                .flatMap(Set::stream)
                .collect(Collectors.toCollection(HashSet::new));
    }

    @Override
    public Set<String> notIn(Collection<K> keys) {
        if (CollectionUtils.isEmpty(keys)) {
            return all();
        }
        var inResult = in(keys);
        return index.values().stream()
                .flatMap(Set::stream)
                .filter(v -> !inResult.contains(v))
                .collect(Collectors.toCollection(HashSet::new));
    }

    @Override
    public Set<String> notIn(Set<String> candidates, Collection<K> keys) {
        if (CollectionUtils.isEmpty(keys)) {
            // Keep in sync with notIn(Collection), which returns every indexed entity here.
            candidates.removeIf(primaryKey -> {
                var keysOfPrimaryKey = invertedIndex.get(primaryKey);
                return CollectionUtils.isEmpty(keysOfPrimaryKey) && !nullKeyValues.contains(primaryKey);
            });
            return candidates;
        }
        var keySet = keys instanceof Set<K> set ? set : new HashSet<>(keys);
        candidates.removeIf(primaryKey -> {
            var keysOfPrimaryKey = invertedIndex.get(primaryKey);
            return CollectionUtils.isEmpty(keysOfPrimaryKey)
                    || keysOfPrimaryKey.stream().anyMatch(keySet::contains);
        });
        return candidates;
    }

    @Override
    public Set<String> lessThan(K key, boolean inclusive) {
        throw new UnsupportedOperationException("Multi-value index does not support lessThan operation");
    }

    @Override
    public Set<String> greaterThan(K key, boolean inclusive) {
        throw new UnsupportedOperationException("Multi-value index does not support greaterThan operation");
    }

    @Override
    public Set<String> isNull() {
        return new HashSet<>(nullKeyValues);
    }

    @Override
    public Set<String> isNotNull() {
        return index.values().stream().flatMap(Set::stream).collect(Collectors.toCollection(HashSet::new));
    }

    @Override
    public Set<String> isNotNull(Set<String> candidates) {
        candidates.removeIf(primaryKey -> CollectionUtils.isEmpty(invertedIndex.get(primaryKey)));
        return candidates;
    }

    @Override
    public Set<String> stringContains(String keyword) {
        throw new UnsupportedOperationException("Multi-value index does not support stringContains operation");
    }

    @Override
    public Set<String> stringContains(Set<String> candidates, String keyword) {
        throw new UnsupportedOperationException("Multi-value index does not support stringContains operation");
    }

    @Override
    public Set<String> stringNotContains(String keyword) {
        throw new UnsupportedOperationException("Multi-value index does not support stringNotContains operation");
    }

    @Override
    public Set<String> stringNotContains(Set<String> candidates, String keyword) {
        throw new UnsupportedOperationException("Multi-value index does not support stringNotContains operation");
    }

    @Override
    public Set<String> stringStartsWith(String prefix) {
        throw new UnsupportedOperationException("Multi-value index does not support stringStartsWith operation");
    }

    @Override
    public Set<String> stringStartsWith(Set<String> candidates, String prefix) {
        throw new UnsupportedOperationException("Multi-value index does not support stringStartsWith operation");
    }

    @Override
    public Set<String> stringNotStartsWith(String prefix) {
        throw new UnsupportedOperationException("Multi-value index does not support stringNotStartsWith operation");
    }

    @Override
    public Set<String> stringNotStartsWith(Set<String> candidates, String prefix) {
        throw new UnsupportedOperationException("Multi-value index does not support stringNotStartsWith operation");
    }

    @Override
    public Set<String> stringEndsWith(String suffix) {
        throw new UnsupportedOperationException("Multi-value index does not support stringEndsWith operation");
    }

    @Override
    public Set<String> stringEndsWith(Set<String> candidates, String suffix) {
        throw new UnsupportedOperationException("Multi-value index does not support stringEndsWith operation");
    }

    @Override
    public Set<String> stringNotEndsWith(String suffix) {
        throw new UnsupportedOperationException("Multi-value index does not support stringNotEndsWith operation");
    }

    @Override
    public Set<String> stringNotEndsWith(Set<String> candidates, String suffix) {
        throw new UnsupportedOperationException("Multi-value index does not support stringNotEndsWith operation");
    }

    @Override
    public Set<String> notEqual(K key) {
        return notIn(Collections.singleton(key));
    }

    @Override
    public Set<String> notEqual(Set<String> candidates, K key) {
        return notIn(candidates, Collections.singleton(key));
    }

    @Override
    public Set<String> equal(K key) {
        var primaryKeys = index.get(key);
        return primaryKeys == null ? new HashSet<>() : new HashSet<>(primaryKeys);
    }

    @Override
    public Set<String> all() {
        return Stream.concat(index.values().stream(), Stream.of(nullKeyValues))
                .flatMap(Set::stream)
                .collect(Collectors.toCollection(HashSet::new));
    }

    class UpsertTransactionalOperation implements TransactionalOperation {

        private final String primaryKey;

        private final @Nullable Set<K> newKeys;

        private boolean committed;

        private Set<K> previousKeys;

        private boolean previousNullKey;

        UpsertTransactionalOperation(String primaryKey, @Nullable Set<K> newKeys) {
            this.primaryKey = primaryKey;
            this.newKeys = newKeys;
        }

        @Override
        public void prepare() {
            this.previousKeys = invertedIndex.get(primaryKey);
            this.previousNullKey = nullKeyValues.contains(primaryKey);
        }

        @Override
        public void commit() {
            if (committed) {
                return;
            }
            committed = true;
            if (Objects.equals(previousKeys, newKeys)) {
                return;
            }
            invertedIndex.put(primaryKey, CompactSets.of(newKeys));
            // remove previous keys
            if (!CollectionUtils.isEmpty(previousKeys)) {
                previousKeys.forEach(key -> index.computeIfPresent(key, (k, v) -> {
                    v.remove(primaryKey);
                    return v.isEmpty() ? null : v;
                }));
            }
            // add new keys
            if (!CollectionUtils.isEmpty(newKeys)) {
                for (K key : newKeys) {
                    index.compute(key, (k, v) -> {
                        if (v == null) {
                            v = ConcurrentHashMap.newKeySet();
                        }
                        if (spec.isUnique() && !v.isEmpty()) {
                            throw new DuplicateKeyException(
                                    String.format("Duplicate key '%s' for extension '%s'", k, primaryKey));
                        }
                        v.add(primaryKey);
                        return v;
                    });
                }
                nullKeyValues.remove(primaryKey);
            } else {
                nullKeyValues.add(primaryKey);
            }
        }

        @Override
        public void rollback() {
            if (Objects.equals(this.previousKeys, newKeys) || !committed) {
                return;
            }
            // remove possibly added new keys
            if (!CollectionUtils.isEmpty(newKeys)) {
                newKeys.forEach(key -> index.computeIfPresent(key, (k, v) -> {
                    v.remove(primaryKey);
                    return v.isEmpty() ? null : v;
                }));
            }
            // add previous keys
            if (this.previousKeys == null) {
                // remove from inverted index
                invertedIndex.remove(primaryKey);
            } else {
                this.previousKeys.forEach(key -> index.compute(key, (k, v) -> {
                    if (v == null) {
                        v = ConcurrentHashMap.newKeySet();
                    }
                    // No need to check duplicate here, as it was already present before.
                    v.add(primaryKey);
                    return v;
                }));
                invertedIndex.put(primaryKey, this.previousKeys);
            }
            if (previousNullKey) {
                nullKeyValues.add(primaryKey);
            } else {
                nullKeyValues.remove(primaryKey);
            }
        }
    }

    class DeleteTransactionalOperation implements TransactionalOperation {

        private final String primaryKey;

        private boolean committed;

        private Set<K> previousKeys;

        private boolean previousNullKey;

        DeleteTransactionalOperation(String primaryKey) {
            this.primaryKey = primaryKey;
        }

        @Override
        public void prepare() {
            this.previousKeys = invertedIndex.get(primaryKey);
            this.previousNullKey = nullKeyValues.contains(primaryKey);
        }

        @Override
        public void commit() {
            if (committed) {
                return;
            }
            committed = true;
            invertedIndex.remove(primaryKey);
            if (this.previousKeys != null) {
                this.previousKeys.forEach(key -> index.computeIfPresent(key, (k, v) -> {
                    v.remove(primaryKey);
                    return v.isEmpty() ? null : v;
                }));
            }
            nullKeyValues.remove(primaryKey);
        }

        @Override
        public void rollback() {
            if (this.previousKeys == null || !committed) {
                return;
            }
            if (previousNullKey) {
                nullKeyValues.add(primaryKey);
            } else {
                nullKeyValues.remove(primaryKey);
            }
            // add previous keys
            this.previousKeys.forEach(key -> index.compute(key, (k, v) -> {
                if (v == null) {
                    v = ConcurrentHashMap.newKeySet();
                }
                v.add(primaryKey);
                return v;
            }));
            invertedIndex.put(primaryKey, this.previousKeys);
        }
    }

    private void ensureStringKeyType() {
        Assert.isTrue(
                getKeyType() == String.class || getKeyType() == UnknownKey.class,
                "Key type must be String for this operation");
    }
}
