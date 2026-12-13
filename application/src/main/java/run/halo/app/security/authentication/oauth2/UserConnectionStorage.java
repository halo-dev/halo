package run.halo.app.security.authentication.oauth2;

import io.r2dbc.spi.Readable;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.ReactiveTransactionManager;
import run.halo.app.core.extension.UserConnection;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.storage.FieldMapping;
import run.halo.app.extension.storage.LabelStorageStrategy;
import run.halo.app.extension.storage.RelationalEntityMapping;
import run.halo.app.extension.storage.RelationalExtensionStorage;
import run.halo.app.extension.storage.RowReadUtils;
import run.halo.app.extension.storage.SqlQueryTranslator;

/** Relational storage for {@link UserConnection}, queried by username, registration id, and provider user id. */
@Component
public class UserConnectionStorage extends RelationalExtensionStorage<UserConnection> {

    public static final String TABLE_NAME = "user_connections";

    public UserConnectionStorage(
            DatabaseClient databaseClient,
            ReactiveTransactionManager transactionManager,
            LabelStorageStrategy labelStorage,
            SqlQueryTranslator queryTranslator) {
        super(databaseClient, transactionManager, labelStorage, queryTranslator, new Mapping());
    }

    static final class Mapping implements RelationalEntityMapping<UserConnection> {

        private static final String COL_REGISTRATION_ID = "registration_id";
        private static final String COL_USERNAME = "username";
        private static final String COL_PROVIDER_USER_ID = "provider_user_id";
        private static final String COL_UPDATED_AT = "updated_at";

        private static final List<ColumnSpec> COLUMNS = List.of(
                new ColumnSpec(COL_REGISTRATION_ID, String.class),
                new ColumnSpec(COL_USERNAME, String.class),
                new ColumnSpec(COL_PROVIDER_USER_ID, String.class),
                new ColumnSpec(COL_UPDATED_AT, Instant.class));

        private static final Map<String, FieldMapping> FIELDS = RelationalEntityMapping.fieldMappings()
                .column("spec.registrationId", COL_REGISTRATION_ID, String.class, true)
                .column("spec.username", COL_USERNAME, String.class, true)
                .column("spec.providerUserId", COL_PROVIDER_USER_ID, String.class, true)
                .build();

        @Override
        public Class<UserConnection> extensionType() {
            return UserConnection.class;
        }

        @Override
        public String tableName() {
            return TABLE_NAME;
        }

        @Override
        public List<ColumnSpec> entityColumns() {
            return COLUMNS;
        }

        @Override
        public Map<String, FieldMapping> entityFieldMappings() {
            return FIELDS;
        }

        @Override
        public Map<String, @Nullable Object> extractEntityColumns(UserConnection connection) {
            var spec = connection.getSpec();
            var values = new LinkedHashMap<String, @Nullable Object>(COLUMNS.size());
            values.put(COL_REGISTRATION_ID, spec == null ? null : spec.getRegistrationId());
            values.put(COL_USERNAME, spec == null ? null : spec.getUsername());
            values.put(COL_PROVIDER_USER_ID, spec == null ? null : spec.getProviderUserId());
            values.put(COL_UPDATED_AT, spec == null ? null : spec.getUpdatedAt());
            return values;
        }

        @Override
        public UserConnection mapRow(Readable row, Metadata metadata) {
            var connection = new UserConnection();
            connection.setMetadata(metadata);
            var spec = new UserConnection.UserConnectionSpec();
            spec.setRegistrationId(RowReadUtils.readString(row, COL_REGISTRATION_ID));
            spec.setUsername(RowReadUtils.readString(row, COL_USERNAME));
            spec.setProviderUserId(RowReadUtils.readString(row, COL_PROVIDER_USER_ID));
            spec.setUpdatedAt(RowReadUtils.readInstant(row, COL_UPDATED_AT));
            connection.setSpec(spec);
            return connection;
        }
    }
}
