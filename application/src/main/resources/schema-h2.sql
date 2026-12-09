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
        IF NOT EXISTS notifications(
            name VARCHAR(64) NOT NULL,
            recipient VARCHAR(255) NOT NULL,
            reason_type VARCHAR(255),
            title VARCHAR(512) NOT NULL,
            raw_content CLOB,
            html_content CLOB,
            unread BOOLEAN NOT NULL DEFAULT TRUE,
            last_read_at TIMESTAMP,
            created_at TIMESTAMP NOT NULL,
            PRIMARY KEY(name)
        );

CREATE
    INDEX IF NOT EXISTS idx_notifications_recipient_unread_created ON
    notifications(
        recipient,
        unread,
        created_at DESC
    );

CREATE
    INDEX IF NOT EXISTS idx_notifications_recipient_created ON
    notifications(
        recipient,
        created_at DESC
    );

CREATE
    INDEX IF NOT EXISTS idx_notifications_unread_created ON
    notifications(
        unread,
        created_at
    );

CREATE
    TABLE
        IF NOT EXISTS notification_unsubscriptions(
            recipient VARCHAR(255) NOT NULL,
            reason_type VARCHAR(255) NOT NULL,
            created_at TIMESTAMP NOT NULL,
            PRIMARY KEY(
                recipient,
                reason_type
            )
        );
