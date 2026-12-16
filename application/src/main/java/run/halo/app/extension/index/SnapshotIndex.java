package run.halo.app.extension.index;

import java.io.IOException;

/** Internal streaming snapshot hooks implemented by the built-in indices. */
interface SnapshotIndex {

    /** Returns the key type string stored in the snapshot header. */
    String snapshotKeyType();

    /** Writes the null keys and entries sections of this index in v3 snapshot format. */
    void writeSnapshot(IndexSnapshotCodec.Writer writer) throws IOException;

    /** Restores this index from a reader positioned at its null keys section. */
    void restoreSnapshot(IndexSnapshotCodec.Reader reader, PrimaryKeyPool primaryKeys);

    /** Restores this index from a materialized snapshot, sharing canonical primary keys with the caller. */
    void restoreSnapshot(IndexSnapshot snapshot, PrimaryKeyPool primaryKeys);
}
