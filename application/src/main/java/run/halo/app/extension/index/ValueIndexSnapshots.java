package run.halo.app.extension.index;

import java.io.IOException;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentNavigableMap;
import java.util.function.BiConsumer;

/** Shared snapshot serialization for value indices. */
final class ValueIndexSnapshots {

    private ValueIndexSnapshots() {}

    static <K extends Comparable<K>> IndexSnapshot dump(
            String name,
            String fingerprint,
            Class<K> keyType,
            ConcurrentNavigableMap<K, Set<String>> index,
            Set<String> nullKeyValues) {
        var entries = index.entrySet().stream()
                .map(e -> new IndexSnapshot.Entry(List.of(IndexKeyCodec.encode(e.getKey())), List.copyOf(e.getValue())))
                .toList();
        return new IndexSnapshot(name, fingerprint, keyType.getName(), entries, List.copyOf(nullKeyValues));
    }

    static <K extends Comparable<K>> void writeSnapshot(
            IndexSnapshotCodec.Writer writer, ConcurrentNavigableMap<K, Set<String>> index, Set<String> nullKeyValues)
            throws IOException {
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

    static <K extends Comparable<K>> void restoreSnapshot(
            IndexSnapshot snapshot,
            PrimaryKeyPool primaryKeys,
            Class<K> keyType,
            ConcurrentNavigableMap<K, Set<String>> index,
            Set<String> nullKeyValues,
            BiConsumer<String, K> invertedIndexWriter) {
        for (var entry : snapshot.entries()) {
            K key = IndexKeyCodec.decode(keyType, entry.keyParts().getFirst());
            var bucket = ConcurrentHashMap.<String>newKeySet();
            for (var primaryKey : entry.primaryKeys()) {
                var canonical = primaryKeys.canonicalize(primaryKey);
                bucket.add(canonical);
                invertedIndexWriter.accept(canonical, key);
            }
            index.put(key, bucket);
        }
        snapshot.nullKeys().forEach(primaryKey -> nullKeyValues.add(primaryKeys.canonicalize(primaryKey)));
    }

    static <K extends Comparable<K>> void restoreSnapshot(
            IndexSnapshotCodec.Reader reader,
            PrimaryKeyPool primaryKeys,
            Class<K> keyType,
            ConcurrentNavigableMap<K, Set<String>> index,
            Set<String> nullKeyValues,
            BiConsumer<String, K> invertedIndexWriter) {
        var nullKeyCount = reader.readCount();
        for (var i = 0; i < nullKeyCount; i++) {
            nullKeyValues.add(primaryKeys.canonicalize(reader.readString()));
        }
        var entryCount = reader.readCount();
        for (var i = 0; i < entryCount; i++) {
            var partCount = reader.readCount();
            if (partCount != 1) {
                throw new IndexSnapshotCorruptedException("Invalid key part count: " + partCount);
            }
            K key = IndexKeyCodec.decode(keyType, reader.readString());
            var primaryKeyCount = reader.readCount();
            var bucket = ConcurrentHashMap.<String>newKeySet();
            for (var j = 0; j < primaryKeyCount; j++) {
                var primaryKey = primaryKeys.canonicalize(reader.readString());
                bucket.add(primaryKey);
                invertedIndexWriter.accept(primaryKey, key);
            }
            index.put(key, bucket);
        }
    }
}
