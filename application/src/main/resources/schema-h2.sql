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

CREATE
    TABLE
        IF NOT EXISTS users(
            name VARCHAR(255) NOT NULL,
            generate_name VARCHAR(255),
            version BIGINT NOT NULL DEFAULT 0,
            creation_timestamp TIMESTAMP(6) WITH TIME ZONE NOT NULL,
            deletion_timestamp TIMESTAMP(6) WITH TIME ZONE,
            finalizers CLOB,
            annotations CLOB,
            display_name VARCHAR(512),
            avatar CLOB,
            email VARCHAR(320),
            email_verified BOOLEAN NOT NULL,
            phone VARCHAR(255),
            encoded_password CLOB,
            bio CLOB,
            registered_at TIMESTAMP(6) WITH TIME ZONE,
            two_factor_auth_enabled BOOLEAN,
            totp_encrypted_secret CLOB,
            disabled BOOLEAN,
            login_history_limit INT,
            permalink CLOB,
            PRIMARY KEY(name)
        );

CREATE
    INDEX IF NOT EXISTS idx_users_email ON
    users(email);

CREATE
    INDEX IF NOT EXISTS idx_users_creation ON
    users(
        creation_timestamp,
        name
    );

CREATE
    INDEX IF NOT EXISTS idx_users_deletion ON
    users(deletion_timestamp);

CREATE
    TABLE
        IF NOT EXISTS user_roles(
            user_name VARCHAR(255) NOT NULL,
            role_name VARCHAR(255) NOT NULL,
            PRIMARY KEY(
                user_name,
                role_name
            )
        );

CREATE
    INDEX IF NOT EXISTS idx_user_roles_role ON
    user_roles(
        role_name,
        user_name
    );

CREATE
    TABLE
        IF NOT EXISTS role_bindings(
            name VARCHAR(255) NOT NULL,
            generate_name VARCHAR(255),
            version BIGINT NOT NULL DEFAULT 0,
            creation_timestamp TIMESTAMP(6) WITH TIME ZONE NOT NULL,
            deletion_timestamp TIMESTAMP(6) WITH TIME ZONE,
            finalizers CLOB,
            annotations CLOB,
            role_ref_kind VARCHAR(255),
            role_ref_name VARCHAR(255),
            role_ref_api_group VARCHAR(255),
            subjects CLOB,
            PRIMARY KEY(name)
        );

CREATE
    INDEX IF NOT EXISTS idx_role_bindings_role_name ON
    role_bindings(role_ref_name);

CREATE
    INDEX IF NOT EXISTS idx_role_bindings_creation ON
    role_bindings(
        creation_timestamp,
        name
    );

CREATE
    INDEX IF NOT EXISTS idx_role_bindings_deletion ON
    role_bindings(deletion_timestamp);

CREATE
    TABLE
        IF NOT EXISTS role_binding_subjects(
            binding_name VARCHAR(255) NOT NULL,
            subject_key VARCHAR(255) NOT NULL,
            PRIMARY KEY(
                binding_name,
                subject_key
            )
        );

CREATE
    INDEX IF NOT EXISTS idx_role_binding_subjects_key ON
    role_binding_subjects(
        subject_key,
        binding_name
    );

CREATE
    TABLE
        IF NOT EXISTS user_connections(
            name VARCHAR(255) NOT NULL,
            generate_name VARCHAR(255),
            version BIGINT NOT NULL DEFAULT 0,
            creation_timestamp TIMESTAMP(6) WITH TIME ZONE NOT NULL,
            deletion_timestamp TIMESTAMP(6) WITH TIME ZONE,
            finalizers CLOB,
            annotations CLOB,
            registration_id VARCHAR(255),
            username VARCHAR(255),
            provider_user_id VARCHAR(512),
            updated_at TIMESTAMP(6) WITH TIME ZONE,
            PRIMARY KEY(name)
        );

CREATE
    INDEX IF NOT EXISTS idx_user_connections_username ON
    user_connections(username);

CREATE
    INDEX IF NOT EXISTS idx_user_connections_registration ON
    user_connections(registration_id);

CREATE
    INDEX IF NOT EXISTS idx_user_connections_provider_user ON
    user_connections(provider_user_id);

CREATE
    INDEX IF NOT EXISTS idx_user_connections_creation ON
    user_connections(
        creation_timestamp,
        name
    );

CREATE
    INDEX IF NOT EXISTS idx_user_connections_deletion ON
    user_connections(deletion_timestamp);

CREATE
    TABLE
        IF NOT EXISTS personal_access_tokens(
            name VARCHAR(255) NOT NULL,
            generate_name VARCHAR(255),
            version BIGINT NOT NULL DEFAULT 0,
            creation_timestamp TIMESTAMP(6) WITH TIME ZONE NOT NULL,
            deletion_timestamp TIMESTAMP(6) WITH TIME ZONE,
            finalizers CLOB,
            annotations CLOB,
            token_name VARCHAR(255),
            description CLOB,
            expires_at TIMESTAMP(6) WITH TIME ZONE,
            roles CLOB,
            scopes CLOB,
            username VARCHAR(255),
            revoked BOOLEAN NOT NULL,
            revokes_at TIMESTAMP(6) WITH TIME ZONE,
            last_used TIMESTAMP(6) WITH TIME ZONE,
            token_id VARCHAR(255),
            PRIMARY KEY(name)
        );

CREATE
    INDEX IF NOT EXISTS idx_personal_access_tokens_username ON
    personal_access_tokens(username);

CREATE
    INDEX IF NOT EXISTS idx_personal_access_tokens_token_id ON
    personal_access_tokens(token_id);

CREATE
    INDEX IF NOT EXISTS idx_personal_access_tokens_creation ON
    personal_access_tokens(
        creation_timestamp,
        name
    );

CREATE
    INDEX IF NOT EXISTS idx_personal_access_tokens_deletion ON
    personal_access_tokens(deletion_timestamp);

CREATE
    TABLE
        IF NOT EXISTS devices(
            name VARCHAR(255) NOT NULL,
            generate_name VARCHAR(255),
            version BIGINT NOT NULL DEFAULT 0,
            creation_timestamp TIMESTAMP(6) WITH TIME ZONE NOT NULL,
            deletion_timestamp TIMESTAMP(6) WITH TIME ZONE,
            finalizers CLOB,
            annotations CLOB,
            session_id VARCHAR(512),
            principal_name VARCHAR(255),
            ip_address VARCHAR(129),
            user_agent CLOB,
            remember_me_series_id VARCHAR(255),
            last_accessed_time TIMESTAMP(6) WITH TIME ZONE,
            last_authenticated_time TIMESTAMP(6) WITH TIME ZONE,
            browser VARCHAR(255),
            os VARCHAR(255),
            PRIMARY KEY(name)
        );

CREATE
    INDEX IF NOT EXISTS idx_devices_principal ON
    devices(principal_name);

CREATE
    INDEX IF NOT EXISTS idx_devices_creation ON
    devices(
        creation_timestamp,
        name
    );

CREATE
    INDEX IF NOT EXISTS idx_devices_deletion ON
    devices(deletion_timestamp);
