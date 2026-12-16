package run.halo.app.extension.index;

import java.util.Collection;
import java.util.Set;
import org.jspecify.annotations.Nullable;

/** Compact immutable sets for per-primary-key index state. */
final class CompactSets {

    private CompactSets() {}

    static <T> Set<T> of(@Nullable Collection<T> values) {
        if (values == null || values.isEmpty()) {
            return Set.of();
        }
        if (values.size() == 1) {
            return Set.of(values.iterator().next());
        }
        if (values.size() == 2) {
            var iterator = values.iterator();
            var first = iterator.next();
            var second = iterator.next();
            return first.equals(second) ? Set.of(first) : Set.of(first, second);
        }
        return Set.copyOf(values);
    }
}
