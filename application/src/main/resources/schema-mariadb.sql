CREATE
    TABLE
        IF NOT EXISTS extensions(
            name VARCHAR(255) NOT NULL COLLATE utf8mb4_bin,
            DATA longblob,
            version BIGINT,
            PRIMARY KEY(name)
        );

CREATE
    TABLE
        IF NOT EXISTS extension_labels(
            resource_type VARCHAR(128) NOT NULL COLLATE utf8mb4_bin,
            resource_name VARCHAR(255) NOT NULL COLLATE utf8mb4_bin,
            label_key VARCHAR(255) NOT NULL COLLATE utf8mb4_bin,
            label_value VARCHAR(255) NOT NULL COLLATE utf8mb4_bin,
            PRIMARY KEY(
                resource_type,
                resource_name,
                label_key
            ),
            INDEX idx_extension_labels_lookup(
                resource_type,
                label_key,
                label_value
            )
        );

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

CREATE
    TABLE
        IF NOT EXISTS remember_me_tokens(
            name VARCHAR(255) NOT NULL COLLATE utf8mb4_bin,
            generate_name VARCHAR(255),
            version BIGINT NOT NULL DEFAULT 0,
            creation_timestamp DATETIME(6) NOT NULL,
            deletion_timestamp DATETIME(6),
            finalizers LONGTEXT,
            annotations LONGTEXT,
            username VARCHAR(255) NOT NULL COLLATE utf8mb4_bin,
            series VARCHAR(255) NOT NULL COLLATE utf8mb4_bin,
            token_value VARCHAR(512) NOT NULL,
            last_used DATETIME(6),
            previous_token_value VARCHAR(512),
            PRIMARY KEY(name),
            INDEX idx_remember_me_tokens_series(
                series,
                deletion_timestamp
            ),
            INDEX idx_remember_me_tokens_username(
                username,
                deletion_timestamp
            ),
            INDEX idx_remember_me_tokens_creation(
                creation_timestamp,
                name
            ),
            INDEX idx_remember_me_tokens_deletion(deletion_timestamp)
        );
