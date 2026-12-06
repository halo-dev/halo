package run.halo.app.extension.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import io.r2dbc.spi.ConnectionFactories;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.convert.support.DefaultConversionService;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.data.r2dbc.mapping.R2dbcMappingContext;
import org.springframework.data.r2dbc.repository.support.R2dbcRepositoryFactory;
import org.springframework.r2dbc.connection.R2dbcTransactionManager;
import org.springframework.r2dbc.core.DatabaseClient;
import run.halo.app.core.extension.RememberMeToken;
import run.halo.app.extension.DefaultSchemeManager;
import run.halo.app.extension.ExtensionConverterTestSupport;
import run.halo.app.extension.ExtensionStoreUtil;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.Scheme;
import run.halo.app.extension.index.IndexEngineTestSupport;
import run.halo.app.extension.index.IndexSnapshotManager;
import run.halo.app.extension.index.IndexSnapshotWriteBarrier;
import run.halo.app.extension.store.ExtensionStore;
import run.halo.app.extension.store.ExtensionStoreRepository;
import run.halo.app.extension.store.ReactiveExtensionStoreClientImpl;
import run.halo.app.security.authentication.rememberme.RememberMeTokenStorage;

/**
 * Verifies {@link ExtensionDataMigrationCoordinator} migrates legacy {@code extensions} rows into dedicated relational
 * tables with labels, versions, timestamps, crash-recovery idempotency, and legacy cleanup.
 */
class ExtensionDataMigrationIntegrationTest {

    @Test
    void shouldMigrateLegacyRecordsIdempotentlyAndCleanUpOldRows() throws IOException {
        var factory = ConnectionFactories.get(
                "r2dbc:h2:mem:///migration-" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1");
        var template = new R2dbcEntityTemplate(factory);
        ((R2dbcMappingContext) template.getConverter().getMappingContext()).setForceQuote(false);
        var dbClient = template.getDatabaseClient();
        executeSqlScript(dbClient, "schema-h2.sql");
        executeSqlScript(dbClient, "db/migration/h2/V1__create_extension_labels.sql");
        executeSqlScript(dbClient, "db/migration/h2/V2__create_extension_storage_migrations.sql");
        executeSqlScript(dbClient, "db/migration/h2/V3__create_remember_me_tokens.sql");

        var txManager = new R2dbcTransactionManager(factory);
        var repository = new R2dbcRepositoryFactory(template).getRepository(ExtensionStoreRepository.class);
        var legacyStoreClient =
                new ReactiveExtensionStoreClientImpl(repository, template, new IndexSnapshotWriteBarrier());
        var labelStorage = new SharedTableLabelStorage(dbClient);
        var translator = new SqlQueryTranslator(labelStorage, DefaultConversionService.getSharedInstance());
        var tokenStorage = new RememberMeTokenStorage(dbClient, txManager, labelStorage, translator);
        var registry = new ExtensionStorageRegistry(List.of(tokenStorage));

        @SuppressWarnings("unchecked")
        var snapshots = (ObjectProvider<IndexSnapshotManager>) mock(ObjectProvider.class);
        var schemeManager =
                new DefaultSchemeManager(IndexEngineTestSupport.newIndexEngine(), event -> {}, snapshots, registry);
        schemeManager.register(RememberMeToken.class);
        var converter = ExtensionConverterTestSupport.newJsonConverter(schemeManager);

        // Seed 5 legacy RememberMeToken records + 1 unrelated record + 1 old snapshot checkpoint in `extensions`
        var createdAt = Instant.parse("2026-02-01T12:00:00Z");
        for (int i = 1; i <= 5; i++) {
            var token = new RememberMeToken();
            var meta = new Metadata();
            meta.setName("legacy-" + i);
            meta.setCreationTimestamp(createdAt.plusSeconds(i));
            meta.setLabels(Map.of("batch", "b" + (i % 2), "source", "legacy"));
            meta.setAnnotations(Map.of("k", "v" + i));
            meta.setFinalizers(Set.of("f1"));
            token.setMetadata(meta);
            token.setSpec(new RememberMeToken.Spec()
                    .setUsername("user-" + i)
                    .setSeries("series-" + i)
                    .setTokenValue("token-" + i)
                    .setLastUsed(createdAt.plusSeconds(100L + i)));
            var store = converter.convertTo(token);
            // Insert with version = null so R2DBC inserts version = 0, then bump to verify version preservation
            store.setVersion(null);
            var saved = repository.save(store).block();
            saved.setData(store.getData());
            repository.save(saved).block(); // bumps version to 1
        }
        var prefix = ExtensionStoreUtil.buildStoreNamePrefix(Scheme.buildFromType(RememberMeToken.class));
        repository
                .save(new ExtensionStore(IndexSnapshotManager.checkpointName(prefix), "cp".getBytes()))
                .block();
        repository
                .save(new ExtensionStore("/registry/configmaps/keep-me", "{}".getBytes()))
                .block();

        // Run coordinator with small batch size (2) to verify cursor pagination across 3 batches
        var coordinator =
                new ExtensionDataMigrationCoordinator(registry, legacyStoreClient, converter, dbClient, true, 2);
        coordinator.migrateAll().block();

        // 1. All 5 records migrated with full metadata & version preserved
        assertThat(tokenStorage.countBy(null).block()).isEqualTo(5L);
        var migrated3 = tokenStorage.fetch("legacy-3").block();
        assertThat(migrated3).isNotNull();
        assertThat(migrated3.getMetadata().getVersion()).isEqualTo(1L);
        assertThat(migrated3.getMetadata().getCreationTimestamp()).isEqualTo(createdAt.plusSeconds(3));
        assertThat(migrated3.getMetadata().getLabels())
                .containsExactlyInAnyOrderEntriesOf(Map.of("batch", "b1", "source", "legacy"));
        assertThat(migrated3.getMetadata().getAnnotations()).containsExactlyEntriesOf(Map.of("k", "v3"));
        assertThat(migrated3.getMetadata().getFinalizers()).containsExactly("f1");
        assertThat(migrated3.getSpec().getUsername()).isEqualTo("user-3");

        // 2. Legacy RememberMeToken rows & snapshot checkpoint deleted, unrelated record untouched
        var remainingStores = repository.findAll().collectList().block();
        assertThat(remainingStores).extracting(ExtensionStore::getName).containsExactly("/registry/configmaps/keep-me");

        // 3. Migration metadata marked COMPLETED
        var status = dbClient.sql(
                        "SELECT status, migrated_count FROM extension_storage_migrations WHERE storage_key = :key")
                .bind("key", prefix)
                .map(row -> row.get("status", String.class) + ":" + row.get("migrated_count", Long.class))
                .one()
                .block();
        assertThat(status).isEqualTo("COMPLETED:5");

        // 4. Re-running migration is an idempotent no-op
        coordinator.migrateAll().block();
        assertThat(tokenStorage.countBy(null).block()).isEqualTo(5L);
    }

    private static void executeSqlScript(DatabaseClient dbClient, String classpathLocation) throws IOException {
        var sql = new ClassPathResource(classpathLocation).getContentAsString(StandardCharsets.UTF_8);
        for (var statement : sql.split(";")) {
            var trimmed = statement.trim();
            if (!trimmed.isEmpty()) {
                dbClient.sql(trimmed).then().block();
            }
        }
    }
}
