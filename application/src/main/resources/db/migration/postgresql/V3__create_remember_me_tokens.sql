CREATE
    TABLE
        IF NOT EXISTS remember_me_tokens(
            name VARCHAR(255) NOT NULL,
            generate_name VARCHAR(255),
            version BIGINT NOT NULL DEFAULT 0,
            creation_timestamp TIMESTAMPTZ NOT NULL,
            deletion_timestamp TIMESTAMPTZ,
            finalizers TEXT,
            annotations TEXT,
            username VARCHAR(255) NOT NULL,
            series VARCHAR(255) NOT NULL,
            token_value VARCHAR(512) NOT NULL,
            last_used TIMESTAMPTZ,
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
