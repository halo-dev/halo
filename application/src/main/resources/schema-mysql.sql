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
                label_key(191),
                label_value(191),
                resource_name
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

CREATE
    TABLE
        IF NOT EXISTS users(
            name VARCHAR(255) NOT NULL COLLATE utf8mb4_bin,
            generate_name VARCHAR(255),
            version BIGINT NOT NULL DEFAULT 0,
            creation_timestamp DATETIME(6) NOT NULL,
            deletion_timestamp DATETIME(6),
            finalizers LONGTEXT,
            annotations LONGTEXT,
            display_name VARCHAR(512) COLLATE utf8mb4_bin,
            avatar LONGTEXT,
            email VARCHAR(320) COLLATE utf8mb4_bin,
            email_verified BOOLEAN NOT NULL,
            phone VARCHAR(255),
            encoded_password LONGTEXT,
            bio LONGTEXT,
            registered_at DATETIME(6),
            two_factor_auth_enabled BOOLEAN,
            totp_encrypted_secret LONGTEXT,
            disabled BOOLEAN,
            login_history_limit INT,
            permalink LONGTEXT,
            PRIMARY KEY(name),
            INDEX idx_users_email(email),
            INDEX idx_users_creation(
                creation_timestamp,
                name
            ),
            INDEX idx_users_deletion(deletion_timestamp)
        );

CREATE
    TABLE
        IF NOT EXISTS user_roles(
            user_name VARCHAR(255) NOT NULL COLLATE utf8mb4_bin,
            role_name VARCHAR(255) NOT NULL COLLATE utf8mb4_bin,
            PRIMARY KEY(
                user_name,
                role_name
            ),
            INDEX idx_user_roles_role(
                role_name,
                user_name
            )
        );

CREATE
    TABLE
        IF NOT EXISTS role_bindings(
            name VARCHAR(255) NOT NULL COLLATE utf8mb4_bin,
            generate_name VARCHAR(255),
            version BIGINT NOT NULL DEFAULT 0,
            creation_timestamp DATETIME(6) NOT NULL,
            deletion_timestamp DATETIME(6),
            finalizers LONGTEXT,
            annotations LONGTEXT,
            role_ref_kind VARCHAR(255),
            role_ref_name VARCHAR(255) COLLATE utf8mb4_bin,
            role_ref_api_group VARCHAR(255),
            subjects LONGTEXT,
            PRIMARY KEY(name),
            INDEX idx_role_bindings_role_name(role_ref_name),
            INDEX idx_role_bindings_creation(
                creation_timestamp,
                name
            ),
            INDEX idx_role_bindings_deletion(deletion_timestamp)
        );

CREATE
    TABLE
        IF NOT EXISTS role_binding_subjects(
            binding_name VARCHAR(255) NOT NULL COLLATE utf8mb4_bin,
            subject_key VARCHAR(255) NOT NULL COLLATE utf8mb4_bin,
            PRIMARY KEY(
                binding_name,
                subject_key
            ),
            INDEX idx_role_binding_subjects_key(
                subject_key,
                binding_name
            )
        );

CREATE
    TABLE
        IF NOT EXISTS user_connections(
            name VARCHAR(255) NOT NULL COLLATE utf8mb4_bin,
            generate_name VARCHAR(255),
            version BIGINT NOT NULL DEFAULT 0,
            creation_timestamp DATETIME(6) NOT NULL,
            deletion_timestamp DATETIME(6),
            finalizers LONGTEXT,
            annotations LONGTEXT,
            registration_id VARCHAR(255) COLLATE utf8mb4_bin,
            username VARCHAR(255) COLLATE utf8mb4_bin,
            provider_user_id VARCHAR(512) COLLATE utf8mb4_bin,
            updated_at DATETIME(6),
            PRIMARY KEY(name),
            INDEX idx_user_connections_username(username),
            INDEX idx_user_connections_registration(registration_id),
            INDEX idx_user_connections_provider_user(provider_user_id),
            INDEX idx_user_connections_creation(
                creation_timestamp,
                name
            ),
            INDEX idx_user_connections_deletion(deletion_timestamp)
        );

CREATE
    TABLE
        IF NOT EXISTS personal_access_tokens(
            name VARCHAR(255) NOT NULL COLLATE utf8mb4_bin,
            generate_name VARCHAR(255),
            version BIGINT NOT NULL DEFAULT 0,
            creation_timestamp DATETIME(6) NOT NULL,
            deletion_timestamp DATETIME(6),
            finalizers LONGTEXT,
            annotations LONGTEXT,
            token_name VARCHAR(255),
            description LONGTEXT,
            expires_at DATETIME(6),
            roles LONGTEXT,
            scopes LONGTEXT,
            username VARCHAR(255) COLLATE utf8mb4_bin,
            revoked BOOLEAN NOT NULL,
            revokes_at DATETIME(6),
            last_used DATETIME(6),
            token_id VARCHAR(255) COLLATE utf8mb4_bin,
            PRIMARY KEY(name),
            INDEX idx_personal_access_tokens_username(username),
            INDEX idx_personal_access_tokens_token_id(token_id),
            INDEX idx_personal_access_tokens_creation(
                creation_timestamp,
                name
            ),
            INDEX idx_personal_access_tokens_deletion(deletion_timestamp)
        );

CREATE
    TABLE
        IF NOT EXISTS devices(
            name VARCHAR(255) NOT NULL COLLATE utf8mb4_bin,
            generate_name VARCHAR(255),
            version BIGINT NOT NULL DEFAULT 0,
            creation_timestamp DATETIME(6) NOT NULL,
            deletion_timestamp DATETIME(6),
            finalizers LONGTEXT,
            annotations LONGTEXT,
            session_id VARCHAR(512),
            principal_name VARCHAR(255) COLLATE utf8mb4_bin,
            ip_address VARCHAR(129),
            user_agent LONGTEXT,
            remember_me_series_id VARCHAR(255),
            last_accessed_time DATETIME(6),
            last_authenticated_time DATETIME(6),
            browser VARCHAR(255),
            os VARCHAR(255),
            PRIMARY KEY(name),
            INDEX idx_devices_principal(principal_name),
            INDEX idx_devices_creation(
                creation_timestamp,
                name
            ),
            INDEX idx_devices_deletion(deletion_timestamp)
        );
