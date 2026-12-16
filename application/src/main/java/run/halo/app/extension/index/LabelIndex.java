package run.halo.app.extension.index;

import static java.util.stream.Collectors.toUnmodifiableMap;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.ConcurrentNavigableMap;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.util.CollectionUtils;
import run.halo.app.extension.Extension;

/**
 * Label index implementation.
 *
 * @param <E> the type of extension
 * @author johnniang
 * @since 2.22.0
 */
class LabelIndex<E extends Extension> implements LabelIndexQuery, Index<E, String>, SnapshotIndex {

    private final ConcurrentNavigableMap<LabelEntry, Set<String>> index;

    private final ConcurrentMap<String, Set<LabelEntry>> invertedIndex;

    /** Set of primary keys of extensions with empty labels. */
    private final Set<String> emptyLabelsSet;

    public LabelIndex() {
        this.index = new ConcurrentSkipListMap<>();
        this.invertedIndex = new ConcurrentHashMap<>();
        this.emptyLabelsSet = ConcurrentHashMap.newKeySet();
    }

    @Override
    public void close() throws IOException {
        this.index.clear();
        this.invertedIndex.clear();
        this.emptyLabelsSet.clear();
    }

    @Override
    public String getName() {
        return "metadata.labels";
    }

    @Override
    public Class<String> getKeyType() {
        return String.class;
    }

    @Override
    public TransactionalOperation prepareInsert(E extension) {
        var primaryKey = extension.getMetadata().getName();
        var labels = extension.getMetadata().getLabels();
        return new UpsertTransactionalOperation(primaryKey, labels);
    }

    @Override
    public TransactionalOperation prepareUpdate(E extension) {
        var primaryKey = extension.getMetadata().getName();
        var labels = extension.getMetadata().getLabels();
        return new UpsertTransactionalOperation(primaryKey, labels);
    }

    @Override
    public TransactionalOperation prepareDelete(String primaryKey) {
        return new DeleteTransactionalOperation(primaryKey);
    }

    @Override
    public IndexSnapshot dump() {
        var entries = index.entrySet().stream()
                .map(e -> new IndexSnapshot.Entry(
                        List.of(e.getKey().labelKey(), e.getKey().labelValue()), List.copyOf(e.getValue())))
                .toList();
        return new IndexSnapshot(getName(), getFingerprint(), "label", entries, List.of());
    }

    @Override
    public void restore(IndexSnapshot snapshot) {
        restoreSnapshot(snapshot, new PrimaryKeyPool());
    }

    @Override
    public void restoreSnapshot(IndexSnapshot snapshot, PrimaryKeyPool primaryKeys) {
        var entriesByPrimaryKey = new HashMap<String, List<LabelEntry>>();
        for (var entry : snapshot.entries()) {
            var labelEntry =
                    new LabelEntry(entry.keyParts().get(0), entry.keyParts().get(1));
            var bucket = ConcurrentHashMap.<String>newKeySet();
            for (var primaryKey : entry.primaryKeys()) {
                var canonical = primaryKeys.canonicalize(primaryKey);
                bucket.add(canonical);
                entriesByPrimaryKey
                        .computeIfAbsent(canonical, ignored -> new ArrayList<>(2))
                        .add(labelEntry);
            }
            index.put(labelEntry, bucket);
        }
        entriesByPrimaryKey.forEach((primaryKey, entries) -> invertedIndex.put(primaryKey, CompactSets.of(entries)));
    }

    @Override
    public void writeSnapshot(IndexSnapshotCodec.Writer writer) throws IOException {
        writer.writeInt(0);
        writer.writeInt(index.size());
        for (var entry : index.entrySet()) {
            writer.writeInt(2);
            writer.writeString(entry.getKey().labelKey());
            writer.writeString(entry.getKey().labelValue());
            var primaryKeys = entry.getValue();
            writer.writeInt(primaryKeys.size());
            for (var primaryKey : primaryKeys) {
                writer.writeString(primaryKey);
            }
        }
    }

    @Override
    public String snapshotKeyType() {
        return "label";
    }

    @Override
    public void restoreSnapshot(IndexSnapshotCodec.Reader reader, PrimaryKeyPool primaryKeys) {
        var nullKeyCount = reader.readCount();
        for (var i = 0; i < nullKeyCount; i++) {
            reader.readString();
        }
        var entriesByPrimaryKey = new HashMap<String, List<LabelEntry>>();
        var entryCount = reader.readCount();
        for (var i = 0; i < entryCount; i++) {
            var partCount = reader.readCount();
            if (partCount != 2) {
                throw new IndexSnapshotCorruptedException("Invalid key part count: " + partCount);
            }
            var labelEntry = new LabelEntry(reader.readString(), reader.readString());
            var primaryKeyCount = reader.readCount();
            var bucket = ConcurrentHashMap.<String>newKeySet();
            for (var j = 0; j < primaryKeyCount; j++) {
                var primaryKey = primaryKeys.canonicalize(reader.readString());
                bucket.add(primaryKey);
                entriesByPrimaryKey
                        .computeIfAbsent(primaryKey, ignored -> new ArrayList<>(2))
                        .add(labelEntry);
            }
            index.put(labelEntry, bucket);
        }
        entriesByPrimaryKey.forEach((primaryKey, entries) -> invertedIndex.put(primaryKey, CompactSets.of(entries)));
    }

    @Override
    public String getFingerprint() {
        return IndexFingerprints.LABEL_FINGERPRINT;
    }

    @Override
    public Set<String> exists(String labelKey) {
        return index
                .subMap(
                        new LabelEntry(labelKey, null), true,
                        new LabelEntry(labelKey, Character.MAX_VALUE + ""), true)
                .values()
                .stream()
                .flatMap(Set::stream)
                .collect(Collectors.toCollection(HashSet::new));
    }

    @Override
    public Set<String> equal(String labelKey, String labelValue) {
        var primaryKeys = index.get(new LabelEntry(labelKey, labelValue));
        return primaryKeys == null ? new HashSet<>() : new HashSet<>(primaryKeys);
    }

    @Override
    public Set<String> notEqual(String labelKey, String labelValue) {
        // collect all primary keys
        var labelEntry = new LabelEntry(labelKey, labelValue);
        return index
                .subMap(
                        new LabelEntry(labelKey, null), true,
                        new LabelEntry(labelKey, Character.MAX_VALUE + ""), true)
                .entrySet()
                .stream()
                .filter(entry -> !Objects.equals(entry.getKey(), labelEntry))
                .map(Map.Entry::getValue)
                .flatMap(Set::stream)
                .collect(Collectors.toCollection(HashSet::new));
    }

    @Override
    public Set<String> in(String labelKey, Collection<String> labelValues) {
        if (CollectionUtils.isEmpty(labelValues)) {
            return new HashSet<>();
        }
        return labelValues.stream()
                .distinct()
                .map(labelValue -> new LabelEntry(labelKey, labelValue))
                .map(index::get)
                .filter(Objects::nonNull)
                .flatMap(Set::stream)
                .collect(Collectors.toCollection(HashSet::new));
    }

    @Override
    public Set<String> notIn(String labelKey, Collection<String> labelValues) {
        if (CollectionUtils.isEmpty(labelValues)) {
            return new HashSet<>();
        }
        var valueSet = labelValues instanceof Set<String> set ? set : Set.copyOf(labelValues);
        return index
                .subMap(
                        new LabelEntry(labelKey, null), true,
                        new LabelEntry(labelKey, Character.MAX_VALUE + ""), true)
                .entrySet()
                .stream()
                .filter(entry -> !valueSet.contains(entry.getKey().labelValue()))
                .map(Map.Entry::getValue)
                .flatMap(Set::stream)
                .collect(Collectors.toCollection(HashSet::new));
    }

    record LabelEntry(String labelKey, @Nullable String labelValue) implements Comparable<LabelEntry> {

        public LabelEntry {
            Objects.requireNonNull(labelKey, "labelKey must not be null");
        }

        @Override
        public int compareTo(LabelEntry o) {
            var compare = Comparator.<String>naturalOrder().compare(this.labelKey, o.labelKey);
            if (compare != 0) {
                return compare;
            }
            return Comparator.nullsFirst(Comparator.<String>naturalOrder()).compare(this.labelValue, o.labelValue);
        }
    }

    class UpsertTransactionalOperation implements TransactionalOperation {

        private final String primaryKey;

        private final Map<String, String> labels;

        private Map<String, String> previousLabels;

        private boolean committed;

        UpsertTransactionalOperation(String primaryKey, Map<String, String> labels) {
            this.primaryKey = primaryKey;
            this.labels = labels;
        }

        @Override
        public void prepare() {
            this.previousLabels = Optional.ofNullable(invertedIndex.get(primaryKey))
                    .map(labelEntries -> labelEntries.stream()
                            .filter(entry -> entry.labelValue() != null)
                            .collect(toUnmodifiableMap(LabelEntry::labelKey, LabelEntry::labelValue)))
                    .orElse(null);
        }

        @Override
        public void commit() {
            if (committed) {
                return;
            }
            this.committed = true;
            // remove old labels
            removeLabels(primaryKey, previousLabels);
            addLabels(primaryKey, labels);
        }

        @Override
        public void rollback() {
            if (!committed) {
                return;
            }
            removeLabels(primaryKey, labels);
            addLabels(primaryKey, previousLabels);
        }
    }

    class DeleteTransactionalOperation implements TransactionalOperation {

        private final String primaryKey;

        private Map<String, String> previousLabels;

        private boolean committed;

        DeleteTransactionalOperation(String primaryKey) {
            this.primaryKey = primaryKey;
        }

        @Override
        public void prepare() {
            this.previousLabels = Optional.ofNullable(invertedIndex.get(primaryKey))
                    .map(labelEntries -> labelEntries.stream()
                            .filter(entry -> entry.labelValue() != null)
                            .collect(toUnmodifiableMap(LabelEntry::labelKey, LabelEntry::labelValue)))
                    .orElse(null);
        }

        @Override
        public void commit() {
            if (committed) {
                return;
            }
            this.committed = true;
            removeLabels(primaryKey, previousLabels);
        }

        @Override
        public void rollback() {
            if (!committed) {
                return;
            }
            addLabels(primaryKey, previousLabels);
        }
    }

    private void removeLabels(String primaryKey, Map<String, String> labels) {
        if (CollectionUtils.isEmpty(labels)) {
            emptyLabelsSet.remove(primaryKey);
            return;
        }
        invertedIndex.remove(primaryKey);
        labels.forEach((labelKey, labelValue) -> {
            var labelEntry = new LabelEntry(labelKey, labelValue);
            index.computeIfPresent(labelEntry, (key, primaryKeys) -> {
                primaryKeys.remove(primaryKey);
                if (primaryKeys.isEmpty()) {
                    return null;
                }
                return primaryKeys;
            });
        });
    }

    private void addLabels(String primaryKey, Map<String, String> labels) {
        if (CollectionUtils.isEmpty(labels)) {
            emptyLabelsSet.add(primaryKey);
            return;
        }
        emptyLabelsSet.remove(primaryKey);
        var labelEntries = new ArrayList<LabelEntry>(labels.size());
        labels.forEach((labelKey, labelValue) -> {
            var labelEntry = new LabelEntry(labelKey, labelValue);
            labelEntries.add(labelEntry);
            index.compute(labelEntry, (key, primaryKeys) -> {
                if (primaryKeys == null) {
                    primaryKeys = ConcurrentHashMap.newKeySet();
                }
                primaryKeys.add(primaryKey);
                return primaryKeys;
            });
        });
        invertedIndex.put(primaryKey, CompactSets.of(labelEntries));
    }
}
