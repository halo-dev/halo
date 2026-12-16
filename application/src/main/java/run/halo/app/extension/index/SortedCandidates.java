package run.halo.app.extension.index;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.concurrent.ConcurrentNavigableMap;
import java.util.function.Function;
import java.util.stream.Stream;

/**
 * Orders candidates by an index key.
 *
 * <p>{@link #order} groups candidates by their index key and orders each group by the tie breaker for full results.
 * {@link #topK} keeps only the requested number of leading entries in a bounded heap for paginated results.
 */
final class SortedCandidates {

    private SortedCandidates() {}

    /**
     * Orders the candidates by their index key, placing candidates without a key first when ascending and last when
     * descending.
     *
     * @param candidates the candidate primary keys
     * @param index the index buckets
     * @param keyAccessor the key of a candidate, or {@code null} when it has none
     * @param scannedEntries how many entries walking the buckets would touch, or {@link Long#MAX_VALUE} when that
     *     cannot be known cheaply; walking is only used when it is cheaper than grouping the candidates
     * @param descending whether the key is ordered descending
     * @param tieBreaker the comparator for candidates that share the same key
     * @return the ordered primary keys, lazily
     */
    static <K extends Comparable<K>> Stream<String> order(
            Set<String> candidates,
            ConcurrentNavigableMap<K, Set<String>> index,
            Function<String, K> keyAccessor,
            long scannedEntries,
            boolean descending,
            Comparator<String> tieBreaker) {
        var keyOfCandidate = new HashMap<String, K>(Math.max(16, candidates.size() * 2));
        var candidatesWithoutKey = new ArrayList<String>();
        for (var candidate : candidates) {
            var key = keyAccessor.apply(candidate);
            if (key == null) {
                candidatesWithoutKey.add(candidate);
            } else {
                keyOfCandidate.put(candidate, key);
            }
        }
        candidatesWithoutKey.sort(tieBreaker);
        var ordered = scannedEntries <= 4L * candidates.size()
                ? walkBuckets(index, keyOfCandidate, descending, tieBreaker)
                : groupByKey(keyOfCandidate, descending, tieBreaker);
        // A null key is the smallest key: first ascending, last descending.
        return descending
                ? Stream.concat(ordered, candidatesWithoutKey.stream())
                : Stream.concat(candidatesWithoutKey.stream(), ordered);
    }

    private static <K extends Comparable<K>> Stream<String> walkBuckets(
            ConcurrentNavigableMap<K, Set<String>> index,
            HashMap<String, K> keyOfCandidate,
            boolean descending,
            Comparator<String> tieBreaker) {
        var entries = descending ? index.descendingMap().entrySet() : index.entrySet();
        return entries.stream().flatMap(entry -> {
            var bucket = new ArrayList<String>();
            for (var candidate : entry.getValue()) {
                // A multi-value candidate belongs to several buckets but is only emitted at its sort key.
                if (Objects.equals(keyOfCandidate.get(candidate), entry.getKey())) {
                    bucket.add(candidate);
                }
            }
            if (bucket.isEmpty()) {
                return Stream.<String>empty();
            }
            bucket.sort(tieBreaker);
            return bucket.stream();
        });
    }

    private static <K extends Comparable<K>> Stream<String> groupByKey(
            HashMap<String, K> keyOfCandidate, boolean descending, Comparator<String> tieBreaker) {
        var groups = new HashMap<K, List<String>>();
        keyOfCandidate.forEach((candidate, key) ->
                groups.computeIfAbsent(key, ignored -> new ArrayList<>()).add(candidate));
        var keys = new ArrayList<>(groups.keySet());
        keys.sort(descending ? Comparator.<K>reverseOrder() : Comparator.<K>naturalOrder());
        return keys.stream().flatMap(key -> {
            var group = groups.get(key);
            group.sort(tieBreaker);
            return group.stream();
        });
    }

    /**
     * Returns the first {@code maxResults} candidates in ascending or descending order of their index key.
     *
     * <p>Only {@code maxResults} candidate entries are kept in memory while scanning the candidates. Candidates without
     * a key are ordered first when ascending and last when descending.
     *
     * @param candidates the candidate primary keys
     * @param maxResults the number of leading candidates to return
     * @param keyAccessor the key of a candidate, or {@code null} when it has none
     * @param descending whether the key is ordered descending
     * @param tieBreaker the comparator for candidates that share the same key
     * @return the first {@code maxResults} candidates in order
     */
    static List<String> topK(
            Collection<String> candidates,
            int maxResults,
            Function<String, Object> keyAccessor,
            boolean descending,
            Comparator<String> tieBreaker) {
        if (maxResults <= 0 || candidates.isEmpty()) {
            return List.of();
        }
        if (maxResults >= candidates.size()) {
            return sortAll(candidates, keyAccessor, descending, tieBreaker);
        }
        Comparator<Entry> comparator = (left, right) -> compareEntries(left, right, descending, tieBreaker);
        // Keep a max-heap of the best maxResults entries so the worst retained entry stays at the root.
        var heap = new PriorityQueue<Entry>(maxResults + 1, comparator.reversed());
        for (var primaryKey : candidates) {
            var key = keyAccessor.apply(primaryKey);
            if (heap.size() < maxResults) {
                heap.offer(new Entry(primaryKey, key));
                continue;
            }
            var worst = heap.peek();
            var compared = compareKeys(key, worst.key, descending);
            if (compared == 0) {
                compared = tieBreaker.compare(primaryKey, worst.primaryKey);
            }
            if (compared < 0) {
                // Reuse the evicted entry so replacing candidates does not keep allocating on sorted input.
                heap.poll();
                worst.primaryKey = primaryKey;
                worst.key = key;
                heap.offer(worst);
            }
        }
        var result = new ArrayList<String>(heap.size());
        while (!heap.isEmpty()) {
            result.add(heap.poll().primaryKey);
        }
        Collections.reverse(result);
        return result;
    }

    /**
     * Returns the first {@code maxResults} candidates in natural order.
     *
     * @param candidates the candidate primary keys
     * @param maxResults the number of leading candidates to return
     * @return the first {@code maxResults} candidates in natural order
     */
    static List<String> topKNatural(Collection<String> candidates, int maxResults) {
        if (maxResults <= 0 || candidates.isEmpty()) {
            return List.of();
        }
        if (maxResults >= candidates.size()) {
            var sorted = new ArrayList<>(candidates);
            sorted.sort(Comparator.naturalOrder());
            return sorted;
        }
        var heap = new PriorityQueue<String>(maxResults + 1, Comparator.reverseOrder());
        for (var candidate : candidates) {
            if (heap.size() < maxResults) {
                heap.offer(candidate);
            } else if (candidate.compareTo(heap.peek()) < 0) {
                heap.poll();
                heap.offer(candidate);
            }
        }
        var result = new ArrayList<String>(heap.size());
        while (!heap.isEmpty()) {
            result.add(heap.poll());
        }
        Collections.reverse(result);
        return result;
    }

    private static List<String> sortAll(
            Collection<String> candidates,
            Function<String, Object> keyAccessor,
            boolean descending,
            Comparator<String> tieBreaker) {
        var entries = new ArrayList<Entry>(candidates.size());
        for (var primaryKey : candidates) {
            entries.add(new Entry(primaryKey, keyAccessor.apply(primaryKey)));
        }
        entries.sort((left, right) -> compareEntries(left, right, descending, tieBreaker));
        var result = new ArrayList<String>(entries.size());
        for (var entry : entries) {
            result.add(entry.primaryKey);
        }
        return result;
    }

    private static int compareEntries(Entry left, Entry right, boolean descending, Comparator<String> tieBreaker) {
        var compared = compareKeys(left.key, right.key, descending);
        return compared != 0 ? compared : tieBreaker.compare(left.primaryKey, right.primaryKey);
    }

    static int compareKeys(Object left, Object right, boolean descending) {
        return descending ? compareKeys(right, left) : compareKeys(left, right);
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static int compareKeys(Object left, Object right) {
        // null first by default
        if (left == null) {
            return right == null ? 0 : -1;
        }
        if (right == null) {
            return 1;
        }
        return ((Comparable) left).compareTo(right);
    }

    private static final class Entry {

        private String primaryKey;

        private Object key;

        private Entry(String primaryKey, Object key) {
            this.primaryKey = primaryKey;
            this.key = key;
        }
    }
}
