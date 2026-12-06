package run.halo.app.security.authentication.rememberme;

import io.r2dbc.spi.Readable;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.ReactiveTransactionManager;
import org.springframework.util.Assert;
import run.halo.app.core.extension.RememberMeToken;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.storage.FieldMapping;
import run.halo.app.extension.storage.LabelStorageStrategy;
import run.halo.app.extension.storage.RelationalEntityMapping;
import run.halo.app.extension.storage.RelationalExtensionStorage;
import run.halo.app.extension.storage.RowReadUtils;
import run.halo.app.extension.storage.SqlQueryTranslator;

/**
 * Relational table storage implementation for {@link RememberMeToken}, backed by {@code remember_me_tokens} and queried
 * purely via SQL without Halo's in-memory index engine.
 */
@Component
public class RememberMeTokenStorage extends RelationalExtensionStorage<RememberMeToken> {

    public static final String TABLE_NAME = "remember_me_tokens";

    public RememberMeTokenStorage(
            DatabaseClient databaseClient,
            ReactiveTransactionManager transactionManager,
            LabelStorageStrategy labelStorage,
            SqlQueryTranslator queryTranslator) {
        super(databaseClient, transactionManager, labelStorage, queryTranslator, new Mapping());
    }

    static final class Mapping implements RelationalEntityMapping<RememberMeToken> {

        private static final String COL_USERNAME = "username";
        private static final String COL_SERIES = "series";
        private static final String COL_TOKEN_VALUE = "token_value";
        private static final String COL_LAST_USED = "last_used";
        private static final String COL_PREVIOUS_TOKEN_VALUE = "previous_token_value";

        private static final List<ColumnSpec> COLUMNS = List.of(
                new ColumnSpec(COL_USERNAME, String.class),
                new ColumnSpec(COL_SERIES, String.class),
                new ColumnSpec(COL_TOKEN_VALUE, String.class),
                new ColumnSpec(COL_LAST_USED, Instant.class),
                new ColumnSpec(COL_PREVIOUS_TOKEN_VALUE, String.class));

        private static final Map<String, FieldMapping> FIELDS = RelationalEntityMapping.fieldMappings()
                .column("spec.username", COL_USERNAME, String.class, false)
                .column("spec.series", COL_SERIES, String.class, false)
                .column("spec.tokenValue", COL_TOKEN_VALUE, String.class, false)
                .column("spec.lastUsed", COL_LAST_USED, Instant.class, true)
                .column("spec.previousTokenValue", COL_PREVIOUS_TOKEN_VALUE, String.class, true)
                .build();

        @Override
        public Class<RememberMeToken> extensionType() {
            return RememberMeToken.class;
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
        public Map<String, @Nullable Object> extractEntityColumns(RememberMeToken token) {
            var spec = token.getSpec();
            Assert.notNull(spec, "RememberMeToken.spec must not be null");
            var values = new LinkedHashMap<String, @Nullable Object>(5);
            values.put(COL_USERNAME, spec.getUsername());
            values.put(COL_SERIES, spec.getSeries());
            values.put(COL_TOKEN_VALUE, spec.getTokenValue());
            values.put(COL_LAST_USED, spec.getLastUsed());
            values.put(COL_PREVIOUS_TOKEN_VALUE, spec.getPreviousTokenValue());
            return values;
        }

        @Override
        public RememberMeToken mapRow(Readable row, Metadata metadata) {
            var token = new RememberMeToken();
            token.setMetadata(metadata);
            var spec = new RememberMeToken.Spec()
                    .setUsername(RowReadUtils.readString(row, COL_USERNAME))
                    .setSeries(RowReadUtils.readString(row, COL_SERIES))
                    .setTokenValue(RowReadUtils.readString(row, COL_TOKEN_VALUE))
                    .setLastUsed(RowReadUtils.readInstant(row, COL_LAST_USED))
                    .setPreviousTokenValue(RowReadUtils.readString(row, COL_PREVIOUS_TOKEN_VALUE));
            token.setSpec(spec);
            return token;
        }
    }
}
