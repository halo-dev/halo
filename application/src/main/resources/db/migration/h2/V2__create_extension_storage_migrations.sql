CREATE
    TABLE
        IF NOT EXISTS extension_storage_migrations(
            storage_key VARCHAR(128) NOT NULL,
            status VARCHAR(32) NOT NULL,
            migrated_count BIGINT NOT NULL DEFAULT 0,
            last_cursor VARCHAR(512),
            started_at TIMESTAMP(6) WITH TIME ZONE,
            completed_at TIMESTAMP(6) WITH TIME ZONE,
            PRIMARY KEY(storage_key)
        );
