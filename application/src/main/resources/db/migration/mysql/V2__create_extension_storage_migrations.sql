CREATE
    TABLE
        IF NOT EXISTS extension_storage_migrations(
            storage_key VARCHAR(128) NOT NULL COLLATE utf8mb4_bin,
            status VARCHAR(32) NOT NULL,
            migrated_count BIGINT NOT NULL DEFAULT 0,
            last_cursor VARCHAR(512) COLLATE utf8mb4_bin,
            started_at DATETIME(6),
            completed_at DATETIME(6),
            PRIMARY KEY(storage_key)
        );
