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
