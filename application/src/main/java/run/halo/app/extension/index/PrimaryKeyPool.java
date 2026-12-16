package run.halo.app.extension.index;

import java.util.HashMap;

/**
 * Local primary key pool for a single snapshot restore. Sharing one canonical instance per primary key avoids retaining
 * duplicate strings across all indices of a type without using global {@link String#intern()}.
 */
final class PrimaryKeyPool {

    private final HashMap<String, String> canonical = new HashMap<>();

    String canonicalize(String primaryKey) {
        var existing = canonical.putIfAbsent(primaryKey, primaryKey);
        return existing == null ? primaryKey : existing;
    }
}
