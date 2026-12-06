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
