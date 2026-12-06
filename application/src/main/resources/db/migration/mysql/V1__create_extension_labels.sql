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
