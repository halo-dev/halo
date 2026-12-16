package run.halo.app.extension.index;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import run.halo.app.extension.Extension;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.MetadataOperator;

class DefaultIndicesSnapshotTest {

    private static DefaultIndices<FakePost> newIndices() {
        var slugSpec =
                (SingleValueIndexSpec<FakePost, String>) IndexSpecs.<FakePost, String>single("spec.slug", String.class)
                        .indexFunc(p -> p.slug)
                        .nullable(false)
                        .build();
        var tagsSpec =
                (MultiValueIndexSpec<FakePost, String>) IndexSpecs.<FakePost, String>multi("spec.tags", String.class)
                        .indexFunc(p -> p.tags)
                        .build();
        return new DefaultIndices<>(
                List.of(new SingleValueIndex<>(slugSpec), new MultiValueIndex<>(tagsSpec), new LabelIndex<>()));
    }

    private static DefaultIndices<FakePost> newSnapshotIndices() {
        var slugSpec =
                (SingleValueIndexSpec<FakePost, String>) IndexSpecs.<FakePost, String>single("spec.slug", String.class)
                        .indexFunc(p -> p.slug)
                        .nullable(false)
                        .build();
        var publishTimeSpec = (SingleValueIndexSpec<FakePost, Instant>)
                IndexSpecs.<FakePost, Instant>single("spec.publishTime", Instant.class)
                        .indexFunc(p -> p.publishTime)
                        .nullable(true)
                        .build();
        var tagsSpec =
                (MultiValueIndexSpec<FakePost, String>) IndexSpecs.<FakePost, String>multi("spec.tags", String.class)
                        .indexFunc(p -> p.tags)
                        .build();
        return new DefaultIndices<>(List.of(
                new SingleValueIndex<>(slugSpec),
                new SingleValueIndex<>(publishTimeSpec),
                new MultiValueIndex<>(tagsSpec),
                new LabelIndex<>()));
    }

    @SuppressWarnings("unchecked")
    private static ValueIndexQuery<String> valueIndex(DefaultIndices<FakePost> indices, String name) {
        return (ValueIndexQuery<String>) indices.getIndex(name);
    }

    @Test
    void completeSnapshotShouldRestoreWithoutVersionGuards() {
        var original = newIndices();
        var old = new FakePost("post-1", "old", null);
        old.getMetadata().setVersion(7L);
        original.insert(old);
        var restored = newIndices();
        assertThat(restored.restore(original.dump())).isTrue();
        assertThat(valueIndex(restored, "spec.slug").equal("old")).containsExactly("post-1");
        restored.delete(old);
        var recreated = new FakePost("post-1", "new", null);
        recreated.getMetadata().setVersion(1L);
        restored.insert(recreated);
        assertThat(valueIndex(restored, "spec.slug").equal("old")).isEmpty();
        assertThat(valueIndex(restored, "spec.slug").equal("new")).containsExactly("post-1");
    }

    @Test
    void changedSpecShouldRejectWholeSnapshot() {
        var original = newIndices();
        original.insert(new FakePost("post-1", "old", null));
        var snapshot = original.dump();
        var changed = new IndicesSnapshot(snapshot.indices().stream()
                .map(index -> new IndexSnapshot(
                        index.name(), "different", index.keyType(), index.entries(), index.nullKeys()))
                .toList());
        var restored = newIndices();
        assertThat(restored.restore(changed)).isFalse();
        assertThat(valueIndex(restored, "spec.slug").equal("old")).isEmpty();
    }

    @Test
    void invalidKeyShouldDiscardPartiallyRestoredIndices() {
        var original = newIndices();
        original.insert(new FakePost("post-1", "old", null));
        var broken = new IndicesSnapshot(original.dump().indices().stream()
                .map(index -> index.name().equals("spec.tags")
                        ? new IndexSnapshot(
                                index.name(),
                                index.fingerprint(),
                                index.keyType(),
                                List.of(new IndexSnapshot.Entry(List.of(), List.of("post-1"))),
                                List.of())
                        : index)
                .toList());
        var restored = newIndices();
        assertThat(restored.restore(broken)).isFalse();
        assertThat(valueIndex(restored, "spec.slug").equal("old")).isEmpty();
        restored.insert(new FakePost("post-2", "current", null));
        assertThat(valueIndex(restored, "spec.slug").equal("current")).containsExactly("post-2");
    }

    @Test
    void streamingSnapshotShouldRoundTripAndCanonicalizePrimaryKeys() throws Exception {
        var original = newSnapshotIndices();
        var first = new FakePost("post-1", "旧值😀", null);
        first.tags = Set.of("java", "halo");
        first.getMetadata().setLabels(Map.of("app", "halo", "env", "prod"));
        var second = new FakePost("post-2", "other", null);
        second.tags = Set.of();
        second.getMetadata().setLabels(Map.of("app", "other"));
        var third = new FakePost("post-3", "third", Instant.parse("2026-01-01T00:00:00Z"));
        original.insert(first);
        original.insert(second);
        original.insert(third);

        var out = new ByteArrayOutputStream();
        original.writeSnapshot("checkpoint-1", out);
        var bytes = out.toByteArray();

        var restored = newSnapshotIndices();
        assertThat(restored.restoreSnapshot(new ByteArrayInputStream(bytes), "checkpoint-1"))
                .isTrue();
        assertThat(valueIndex(restored, "spec.slug").equal("旧值😀")).containsExactly("post-1");
        assertThat(valueIndex(restored, "spec.publishTime").isNull()).containsExactlyInAnyOrder("post-1", "post-2");
        assertThat(valueIndex(restored, "spec.tags").equal("java")).containsExactly("post-1");
        assertThat(valueIndex(restored, "spec.tags").equal("halo")).containsExactly("post-1");
        assertThat(valueIndex(restored, "spec.tags").isNull()).containsExactlyInAnyOrder("post-2", "post-3");
        assertThat(((LabelIndexQuery) restored.getIndex("metadata.labels")).equal("app", "halo"))
                .containsExactly("post-1");

        var slugKey = valueIndex(restored, "spec.slug").equal("旧值😀").iterator().next();
        var tagKey = valueIndex(restored, "spec.tags").equal("java").iterator().next();
        var secondTagKey =
                valueIndex(restored, "spec.tags").equal("halo").iterator().next();
        var labelKey = ((LabelIndexQuery) restored.getIndex("metadata.labels"))
                .equal("app", "halo")
                .iterator()
                .next();
        var nullKey = valueIndex(restored, "spec.publishTime").isNull().stream()
                .filter("post-1"::equals)
                .findFirst()
                .orElseThrow();
        assertThat(tagKey).isSameAs(slugKey);
        assertThat(secondTagKey).isSameAs(slugKey);
        assertThat(labelKey).isSameAs(slugKey);
        assertThat(nullKey).isSameAs(slugKey);

        var restoredAgain = newSnapshotIndices();
        assertThat(restoredAgain.restoreSnapshot(new ByteArrayInputStream(bytes), "checkpoint-1"))
                .isTrue();
        var slugKeyAgain =
                valueIndex(restoredAgain, "spec.slug").equal("旧值😀").iterator().next();
        assertThat(slugKeyAgain).isEqualTo(slugKey).isNotSameAs(slugKey);

        var wrongCheckpoint = newSnapshotIndices();
        assertThat(wrongCheckpoint.restoreSnapshot(new ByteArrayInputStream(bytes), "other"))
                .isFalse();
        assertThat(valueIndex(wrongCheckpoint, "spec.slug").all()).isEmpty();
    }

    @Test
    void streamingRestoreShouldDeduplicateRepeatedPrimaryKeys() throws Exception {
        var original = newSnapshotIndices();
        var post = new FakePost("post-1", "old", null);
        post.tags = Set.of("java", "halo");
        post.getMetadata().setLabels(Map.of("app", "halo", "env", "prod"));
        original.insert(post);
        var snapshot = original.dump();
        var duplicated = new IndicesSnapshot(
                "checkpoint-1",
                snapshot.indices().stream()
                        .map(index -> new IndexSnapshot(
                                index.name(),
                                index.fingerprint(),
                                index.keyType(),
                                index.entries().stream()
                                        .map(entry -> new IndexSnapshot.Entry(
                                                entry.keyParts(),
                                                Stream.concat(
                                                                entry.primaryKeys().stream(),
                                                                entry.primaryKeys().stream()
                                                                        .map(String::new))
                                                        .map(String::new)
                                                        .toList()))
                                        .toList(),
                                Stream.concat(
                                                index.nullKeys().stream(),
                                                index.nullKeys().stream().map(String::new))
                                        .map(String::new)
                                        .toList()))
                        .toList());

        var out = new ByteArrayOutputStream();
        IndexSnapshotCodec.write(duplicated, out);
        var restored = newSnapshotIndices();
        assertThat(restored.restoreSnapshot(new ByteArrayInputStream(out.toByteArray()), "checkpoint-1"))
                .isTrue();
        assertThat(valueIndex(restored, "spec.slug").equal("old")).containsExactly("post-1");
        assertThat(valueIndex(restored, "spec.tags").equal("java")).containsExactly("post-1");
        assertThat(valueIndex(restored, "spec.tags").equal("halo")).containsExactly("post-1");
        assertThat(valueIndex(restored, "spec.publishTime").isNull()).containsExactly("post-1");
        assertThat(((LabelIndexQuery) restored.getIndex("metadata.labels")).equal("app", "halo"))
                .containsExactly("post-1");
        assertThat(((LabelIndexQuery) restored.getIndex("metadata.labels")).equal("env", "prod"))
                .containsExactly("post-1");

        var slugKey = valueIndex(restored, "spec.slug").equal("old").iterator().next();
        var tagKey = valueIndex(restored, "spec.tags").equal("java").iterator().next();
        var secondTagKey =
                valueIndex(restored, "spec.tags").equal("halo").iterator().next();
        var firstLabelKey = ((LabelIndexQuery) restored.getIndex("metadata.labels"))
                .equal("app", "halo")
                .iterator()
                .next();
        var secondLabelKey = ((LabelIndexQuery) restored.getIndex("metadata.labels"))
                .equal("env", "prod")
                .iterator()
                .next();
        var nullKey =
                valueIndex(restored, "spec.publishTime").isNull().iterator().next();
        assertThat(tagKey).isSameAs(slugKey);
        assertThat(secondTagKey).isSameAs(slugKey);
        assertThat(firstLabelKey).isSameAs(slugKey);
        assertThat(secondLabelKey).isSameAs(slugKey);
        assertThat(nullKey).isSameAs(slugKey);
    }

    @Test
    void streamingSnapshotShouldRoundTripEmptyIndices() throws Exception {
        var emptyIndices = new DefaultIndices<FakePost>(List.of());
        var out = new ByteArrayOutputStream();
        emptyIndices.writeSnapshot("empty", out);
        var restored = new DefaultIndices<FakePost>(List.of());
        assertThat(restored.restoreSnapshot(new ByteArrayInputStream(out.toByteArray()), "empty"))
                .isTrue();

        var emptyData = newSnapshotIndices();
        var dataOut = new ByteArrayOutputStream();
        emptyData.writeSnapshot("empty-data", dataOut);
        var restoredData = newSnapshotIndices();
        assertThat(restoredData.restoreSnapshot(new ByteArrayInputStream(dataOut.toByteArray()), "empty-data"))
                .isTrue();
        restoredData.insert(new FakePost("post-1", "fresh", null));
        assertThat(valueIndex(restoredData, "spec.slug").equal("fresh")).containsExactly("post-1");
    }

    @Test
    void streamingRestoreFailureShouldClearPartiallyRestoredIndices() throws Exception {
        var original = newSnapshotIndices();
        var post = new FakePost("post-1", "old", null);
        post.tags = Set.of("java");
        post.getMetadata().setLabels(Map.of("app", "halo"));
        original.insert(post);
        var out = new ByteArrayOutputStream();
        original.writeSnapshot("checkpoint-1", out);
        var bytes = out.toByteArray();

        var truncated = newSnapshotIndices();
        assertThat(truncated.restoreSnapshot(
                        new ByteArrayInputStream(Arrays.copyOf(bytes, bytes.length / 2)), "checkpoint-1"))
                .isFalse();
        assertThat(valueIndex(truncated, "spec.slug").equal("old")).isEmpty();
        truncated.insert(new FakePost("post-2", "rebuilt", null));
        assertThat(valueIndex(truncated, "spec.slug").equal("rebuilt")).containsExactly("post-2");

        var trailingOut = new ByteArrayOutputStream();
        trailingOut.write(bytes);
        trailingOut.write(1);
        var withTrailing = newSnapshotIndices();
        assertThat(withTrailing.restoreSnapshot(new ByteArrayInputStream(trailingOut.toByteArray()), "checkpoint-1"))
                .isFalse();
        assertThat(valueIndex(withTrailing, "spec.slug").equal("old")).isEmpty();
        assertThat(((LabelIndexQuery) withTrailing.getIndex("metadata.labels")).equal("app", "halo"))
                .isEmpty();
        withTrailing.insert(new FakePost("post-3", "after-trailing", null));
        assertThat(valueIndex(withTrailing, "spec.slug").equal("after-trailing"))
                .containsExactly("post-3");
    }

    @Test
    void streamingRestoreShouldRejectUnknownIndexOrFingerprintMismatch() throws Exception {
        var original = newSnapshotIndices();
        original.insert(new FakePost("post-1", "old", null));
        var snapshot = original.dump();

        var wrongFingerprint = new IndicesSnapshot(
                "checkpoint-1",
                snapshot.indices().stream()
                        .map(index -> index.name().equals("spec.slug")
                                ? new IndexSnapshot(
                                        index.name(), "different", index.keyType(), index.entries(), index.nullKeys())
                                : index)
                        .toList());
        var out = new ByteArrayOutputStream();
        IndexSnapshotCodec.write(wrongFingerprint, out);
        var restored = newSnapshotIndices();
        assertThat(restored.restoreSnapshot(new ByteArrayInputStream(out.toByteArray()), "checkpoint-1"))
                .isFalse();
        assertThat(valueIndex(restored, "spec.slug").equal("old")).isEmpty();
        restored.insert(new FakePost("post-2", "after", null));
        assertThat(valueIndex(restored, "spec.slug").equal("after")).containsExactly("post-2");

        var unknownIndex = new IndicesSnapshot(
                "checkpoint-1",
                snapshot.indices().stream()
                        .map(index -> index.name().equals("spec.slug")
                                ? new IndexSnapshot(
                                        "unknown",
                                        index.fingerprint(),
                                        index.keyType(),
                                        index.entries(),
                                        index.nullKeys())
                                : index)
                        .toList());
        var unknownOut = new ByteArrayOutputStream();
        IndexSnapshotCodec.write(unknownIndex, unknownOut);
        var restoredUnknown = newSnapshotIndices();
        assertThat(restoredUnknown.restoreSnapshot(new ByteArrayInputStream(unknownOut.toByteArray()), "checkpoint-1"))
                .isFalse();
        assertThat(valueIndex(restoredUnknown, "spec.slug").equal("old")).isEmpty();

        var incomplete = new IndicesSnapshot(
                "checkpoint-1", snapshot.indices().subList(0, snapshot.indices().size() - 1));
        var incompleteOut = new ByteArrayOutputStream();
        IndexSnapshotCodec.write(incomplete, incompleteOut);
        var restoredIncomplete = newSnapshotIndices();
        assertThat(restoredIncomplete.restoreSnapshot(
                        new ByteArrayInputStream(incompleteOut.toByteArray()), "checkpoint-1"))
                .isFalse();
        assertThat(valueIndex(restoredIncomplete, "spec.slug").equal("old")).isEmpty();
    }

    @Test
    void materializedRestoreShouldCanonicalizePrimaryKeysAcrossIndices() {
        var original = newSnapshotIndices();
        var post = new FakePost("post-1", "old", null);
        post.tags = Set.of("java");
        post.getMetadata().setLabels(Map.of("app", "halo"));
        original.insert(post);
        var snapshot = original.dump();
        var fragmented = new IndicesSnapshot(snapshot.indices().stream()
                .map(index -> new IndexSnapshot(
                        index.name(),
                        index.fingerprint(),
                        index.keyType(),
                        index.entries().stream()
                                .map(entry -> new IndexSnapshot.Entry(
                                        entry.keyParts(),
                                        entry.primaryKeys().stream()
                                                .map(String::new)
                                                .toList()))
                                .toList(),
                        index.nullKeys().stream().map(String::new).toList()))
                .toList());

        var restored = newSnapshotIndices();
        assertThat(restored.restore(fragmented)).isTrue();
        var slugKey = valueIndex(restored, "spec.slug").equal("old").iterator().next();
        var tagKey = valueIndex(restored, "spec.tags").equal("java").iterator().next();
        var labelKey = ((LabelIndexQuery) restored.getIndex("metadata.labels"))
                .equal("app", "halo")
                .iterator()
                .next();
        var nullKey =
                valueIndex(restored, "spec.publishTime").isNull().iterator().next();
        assertThat(tagKey).isSameAs(slugKey);
        assertThat(labelKey).isSameAs(slugKey);
        assertThat(nullKey).isSameAs(slugKey);
    }

    static class FakePost implements Extension {
        private final Metadata metadata = new Metadata();
        String slug;
        Instant publishTime;
        Set<String> tags = Set.of();

        FakePost(String name, String slug, Instant publishTime) {
            metadata.setName(name);
            this.slug = slug;
            this.publishTime = publishTime;
        }

        @Override
        public Metadata getMetadata() {
            return metadata;
        }

        @Override
        public void setMetadata(MetadataOperator metadata) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void setApiVersion(String apiVersion) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void setKind(String kind) {
            throw new UnsupportedOperationException();
        }
    }
}
