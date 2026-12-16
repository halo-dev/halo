package run.halo.app.extension.index;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Function;
import org.junit.jupiter.api.Test;

class SortedCandidatesTest {

    @Test
    void shouldPlaceMissingKeysFirstAscendingAndLastDescending() {
        var candidates = Set.of("a", "b", "c", "d");
        Map<String, Integer> keys = Map.of("a", 2, "c", 1);
        Function<String, Object> keyAccessor = keys::get;
        Comparator<String> tieBreaker = Comparator.naturalOrder();

        assertThat(SortedCandidates.topK(candidates, 4, keyAccessor, false, tieBreaker))
                .containsExactly("b", "d", "c", "a");
        assertThat(SortedCandidates.topK(candidates, 4, keyAccessor, true, tieBreaker))
                .containsExactly("a", "c", "b", "d");
        assertThat(SortedCandidates.topK(candidates, 2, keyAccessor, false, tieBreaker))
                .containsExactly("b", "d");
        assertThat(SortedCandidates.topK(candidates, 2, keyAccessor, true, tieBreaker))
                .containsExactly("a", "c");
        assertThat(SortedCandidates.topK(candidates, 3, keyAccessor, false, tieBreaker))
                .containsExactly("b", "d", "c");
    }

    @Test
    void shouldMatchReferenceOrderForRandomizedKeysAndTieBreakers() {
        var random = new Random(20261216L);
        for (int round = 0; round < 30; round++) {
            var size = random.nextInt(250);
            var candidates = new HashSet<String>();
            var primaryKeys = new HashMap<String, Integer>();
            var secondaryKeys = new HashMap<String, Integer>();
            for (int i = 0; i < size; i++) {
                var name = "item-%03d".formatted(i);
                candidates.add(name);
                if (random.nextInt(5) != 0) {
                    primaryKeys.put(name, random.nextInt(7));
                }
                if (random.nextInt(5) != 0) {
                    secondaryKeys.put(name, random.nextInt(5));
                }
            }
            var secondaryDescending = random.nextBoolean();
            Comparator<String> tieBreaker = (left, right) -> {
                var compared = compareNullable(secondaryKeys.get(left), secondaryKeys.get(right));
                if (secondaryDescending) {
                    compared = -compared;
                }
                return compared != 0 ? compared : left.compareTo(right);
            };

            for (var descending : List.of(false, true)) {
                var expected = new ArrayList<>(candidates);
                expected.sort((left, right) -> {
                    var compared = compareNullable(primaryKeys.get(left), primaryKeys.get(right));
                    if (descending) {
                        compared = -compared;
                    }
                    return compared != 0 ? compared : tieBreaker.compare(left, right);
                });
                for (var maxResults : boundaryLimits(size)) {
                    var expectedResult = expected.subList(0, Math.min(Math.max(maxResults, 0), expected.size()));
                    assertThat(SortedCandidates.topK(candidates, maxResults, primaryKeys::get, descending, tieBreaker))
                            .containsExactlyElementsOf(expectedResult);
                }
            }
        }
    }

    @Test
    void shouldMatchNaturalOrderForRandomizedCandidates() {
        var random = new Random(20261217L);
        for (int round = 0; round < 30; round++) {
            var size = random.nextInt(250);
            var candidates = new HashSet<String>();
            while (candidates.size() < size) {
                candidates.add("candidate-%04d".formatted(random.nextInt(10_000)));
            }
            var expected = candidates.stream().sorted().toList();
            for (var maxResults : boundaryLimits(size)) {
                var expectedResult = expected.subList(0, Math.min(Math.max(maxResults, 0), expected.size()));
                assertThat(SortedCandidates.topKNatural(candidates, maxResults))
                        .containsExactlyElementsOf(expectedResult);
            }
        }
    }

    private static List<Integer> boundaryLimits(int size) {
        return List.of(-1, 0, 1, 2, size / 2, Math.max(0, size - 1), size, size + 1);
    }

    @SuppressWarnings("unchecked")
    private static int compareNullable(Object left, Object right) {
        if (left == null) {
            return right == null ? 0 : -1;
        }
        if (right == null) {
            return 1;
        }
        return ((Comparable<Object>) left).compareTo(right);
    }
}
