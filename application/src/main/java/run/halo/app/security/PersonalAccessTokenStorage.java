package run.halo.app.security;

import io.r2dbc.spi.Readable;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.ReactiveTransactionManager;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.storage.FieldMapping;
import run.halo.app.extension.storage.JsonColumns;
import run.halo.app.extension.storage.LabelStorageStrategy;
import run.halo.app.extension.storage.RelationalEntityMapping;
import run.halo.app.extension.storage.RelationalExtensionStorage;
import run.halo.app.extension.storage.RowReadUtils;
import run.halo.app.extension.storage.SqlQueryTranslator;
import tools.jackson.core.type.TypeReference;

/**
 * Relational storage for {@link PersonalAccessToken}.
 *
 * <p>Only {@code spec.username} is indexed. {@code spec.roles} and {@code spec.scopes} are stored as JSON text because
 * nothing queries them as field selectors.
 */
@Component
public class PersonalAccessTokenStorage extends RelationalExtensionStorage<PersonalAccessToken> {

    public static final String TABLE_NAME = "personal_access_tokens";

    public PersonalAccessTokenStorage(
            DatabaseClient databaseClient,
            ReactiveTransactionManager transactionManager,
            LabelStorageStrategy labelStorage,
            SqlQueryTranslator queryTranslator) {
        super(databaseClient, transactionManager, labelStorage, queryTranslator, new Mapping());
    }

    static final class Mapping implements RelationalEntityMapping<PersonalAccessToken> {

        private static final TypeReference<List<String>> STRINGS = new TypeReference<>() {};

        private static final String COL_TOKEN_NAME = "token_name";
        private static final String COL_DESCRIPTION = "description";
        private static final String COL_EXPIRES_AT = "expires_at";
        private static final String COL_ROLES = "roles";
        private static final String COL_SCOPES = "scopes";
        private static final String COL_USERNAME = "username";
        private static final String COL_REVOKED = "revoked";
        private static final String COL_REVOKES_AT = "revokes_at";
        private static final String COL_LAST_USED = "last_used";
        private static final String COL_TOKEN_ID = "token_id";

        private static final List<ColumnSpec> COLUMNS = List.of(
                new ColumnSpec(COL_TOKEN_NAME, String.class),
                new ColumnSpec(COL_DESCRIPTION, String.class),
                new ColumnSpec(COL_EXPIRES_AT, Instant.class),
                new ColumnSpec(COL_ROLES, String.class),
                new ColumnSpec(COL_SCOPES, String.class),
                new ColumnSpec(COL_USERNAME, String.class),
                new ColumnSpec(COL_REVOKED, Boolean.class),
                new ColumnSpec(COL_REVOKES_AT, Instant.class),
                new ColumnSpec(COL_LAST_USED, Instant.class),
                new ColumnSpec(COL_TOKEN_ID, String.class));

        private static final Map<String, FieldMapping> FIELDS = RelationalEntityMapping.fieldMappings()
                .column("spec.username", COL_USERNAME, String.class, true)
                .build();

        @Override
        public Class<PersonalAccessToken> extensionType() {
            return PersonalAccessToken.class;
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
        public Map<String, @Nullable Object> extractEntityColumns(PersonalAccessToken token) {
            var spec = token.getSpec();
            var values = new LinkedHashMap<String, @Nullable Object>(COLUMNS.size());
            values.put(COL_TOKEN_NAME, spec == null ? null : spec.getName());
            values.put(COL_DESCRIPTION, spec == null ? null : spec.getDescription());
            values.put(COL_EXPIRES_AT, spec == null ? null : spec.getExpiresAt());
            values.put(COL_ROLES, spec == null ? null : JsonColumns.write(spec.getRoles()));
            values.put(COL_SCOPES, spec == null ? null : JsonColumns.write(spec.getScopes()));
            values.put(COL_USERNAME, spec == null ? null : spec.getUsername());
            values.put(COL_REVOKED, spec != null && spec.isRevoked());
            values.put(COL_REVOKES_AT, spec == null ? null : spec.getRevokesAt());
            values.put(COL_LAST_USED, spec == null ? null : spec.getLastUsed());
            values.put(COL_TOKEN_ID, spec == null ? null : spec.getTokenId());
            return values;
        }

        @Override
        public PersonalAccessToken mapRow(Readable row, Metadata metadata) {
            var token = new PersonalAccessToken();
            token.setMetadata(metadata);
            var spec = new PersonalAccessToken.Spec();
            spec.setName(RowReadUtils.readString(row, COL_TOKEN_NAME));
            spec.setDescription(RowReadUtils.readString(row, COL_DESCRIPTION));
            spec.setExpiresAt(RowReadUtils.readInstant(row, COL_EXPIRES_AT));
            spec.setRoles(JsonColumns.read(RowReadUtils.readString(row, COL_ROLES), STRINGS));
            spec.setScopes(JsonColumns.read(RowReadUtils.readString(row, COL_SCOPES), STRINGS));
            spec.setUsername(RowReadUtils.readString(row, COL_USERNAME));
            spec.setRevoked(Boolean.TRUE.equals(RowReadUtils.readBoolean(row, COL_REVOKED)));
            spec.setRevokesAt(RowReadUtils.readInstant(row, COL_REVOKES_AT));
            spec.setLastUsed(RowReadUtils.readInstant(row, COL_LAST_USED));
            spec.setTokenId(RowReadUtils.readString(row, COL_TOKEN_ID));
            token.setSpec(spec);
            return token;
        }
    }
}
