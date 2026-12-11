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
        IF NOT EXISTS notifications(
            name VARCHAR(64) NOT NULL COLLATE utf8mb4_bin,
            recipient VARCHAR(255) NOT NULL COLLATE utf8mb4_bin,
            reason_type VARCHAR(255) COLLATE utf8mb4_bin,
            title VARCHAR(512) NOT NULL,
            raw_content LONGTEXT,
            html_content LONGTEXT,
            unread BOOLEAN NOT NULL DEFAULT TRUE,
            last_read_at DATETIME(6),
            created_at DATETIME(6) NOT NULL,
            PRIMARY KEY(name),
            INDEX idx_notifications_recipient_unread_created(
                recipient,
                unread,
                created_at
            ),
            INDEX idx_notifications_recipient_created(
                recipient,
                created_at
            ),
            INDEX idx_notifications_unread_created(
                unread,
                created_at
            )
        );

CREATE
    TABLE
        IF NOT EXISTS notification_unsubscriptions(
            recipient VARCHAR(255) NOT NULL COLLATE utf8mb4_bin,
            reason_type VARCHAR(255) NOT NULL COLLATE utf8mb4_bin,
            created_at DATETIME(6) NOT NULL,
            PRIMARY KEY(
                recipient,
                reason_type
            )
        );
