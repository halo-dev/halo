CREATE
    TABLE
        IF NOT EXISTS extensions(
            name VARCHAR(255) NOT NULL,
            DATA BLOB,
            version BIGINT,
            PRIMARY KEY(name)
        );

CREATE
    TABLE
        IF NOT EXISTS extension_labels(
            resource_type VARCHAR(128) NOT NULL,
            resource_name VARCHAR(255) NOT NULL,
            label_key VARCHAR(255) NOT NULL,
            label_value VARCHAR(255) NOT NULL,
            PRIMARY KEY(
                resource_type,
                resource_name,
                label_key
            )
        );

CREATE
    INDEX IF NOT EXISTS idx_extension_labels_lookup ON
    extension_labels(
        resource_type,
        label_key,
        label_value,
        resource_name
    );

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

CREATE
    TABLE
        IF NOT EXISTS remember_me_tokens(
            name VARCHAR(255) NOT NULL,
            generate_name VARCHAR(255),
            version BIGINT NOT NULL DEFAULT 0,
            creation_timestamp TIMESTAMP(6) WITH TIME ZONE NOT NULL,
            deletion_timestamp TIMESTAMP(6) WITH TIME ZONE,
            finalizers CLOB,
            annotations CLOB,
            username VARCHAR(255) NOT NULL,
            series VARCHAR(255) NOT NULL,
            token_value VARCHAR(512) NOT NULL,
            last_used TIMESTAMP(6) WITH TIME ZONE,
            previous_token_value VARCHAR(512),
            PRIMARY KEY(name)
        );

CREATE
    INDEX IF NOT EXISTS idx_remember_me_tokens_series ON
    remember_me_tokens(
        series,
        deletion_timestamp
    );

CREATE
    INDEX IF NOT EXISTS idx_remember_me_tokens_username ON
    remember_me_tokens(
        username,
        deletion_timestamp
    );

CREATE
    INDEX IF NOT EXISTS idx_remember_me_tokens_creation ON
    remember_me_tokens(
        creation_timestamp,
        name
    );

CREATE
    INDEX IF NOT EXISTS idx_remember_me_tokens_deletion ON
    remember_me_tokens(deletion_timestamp);
