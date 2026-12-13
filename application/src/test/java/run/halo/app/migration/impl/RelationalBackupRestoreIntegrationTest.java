package run.halo.app.migration.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import io.r2dbc.spi.ConnectionFactories;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.convert.support.DefaultConversionService;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.core.io.buffer.DefaultDataBufferFactory;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.data.r2dbc.mapping.R2dbcMappingContext;
import org.springframework.data.r2dbc.repository.support.R2dbcRepositoryFactory;
import org.springframework.r2dbc.connection.R2dbcTransactionManager;
import org.springframework.r2dbc.core.DatabaseClient;
import run.halo.app.core.extension.RememberMeToken;
import run.halo.app.extension.ConfigMap;
import run.halo.app.extension.DefaultSchemeManager;
import run.halo.app.extension.ExtensionConverterTestSupport;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.index.IndexEngine;
import run.halo.app.extension.index.IndexEngineTestSupport;
import run.halo.app.extension.index.IndexSnapshotManager;
import run.halo.app.extension.index.IndexSnapshotWriteBarrier;
import run.halo.app.extension.storage.DefaultExtensionRecordStore;
import run.halo.app.extension.storage.ExtensionStorageRegistry;
import run.halo.app.extension.storage.SharedTableLabelStorage;
import run.halo.app.extension.storage.SqlQueryTranslator;
import run.halo.app.extension.store.ExtensionStore;
import run.halo.app.extension.store.ExtensionStoreRepository;
import run.halo.app.extension.store.ReactiveExtensionStoreClient;
import run.halo.app.infra.BackupRootGetter;
import run.halo.app.infra.properties.HaloProperties;
import run.halo.app.migration.Backup;
import run.halo.app.security.authentication.rememberme.RememberMeTokenStorage;

/**
 * Verifies {@link MigrationServiceImpl} backs up both legacy {@code extensions} rows and relational table rows, and
 * restores them back to their respective storage backends.
 */
class RelationalBackupRestoreIntegrationTest {

    @TempDir
    Path tempDir;

    @Test
    void shouldBackupAndRestoreBothLegacyAndRelationalExtensions() throws IOException {
        var factory = ConnectionFactories.get(
                "r2dbc:h2:mem:///backup-" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1");
        var template = new R2dbcEntityTemplate(factory);
        ((R2dbcMappingContext) template.getConverter().getMappingContext()).setForceQuote(false);
        var dbClient = template.getDatabaseClient();
        executeSqlScript(dbClient, "schema-h2.sql");

        var txManager = new R2dbcTransactionManager(factory);
        var repository = new R2dbcRepositoryFactory(template).getRepository(ExtensionStoreRepository.class);
        var labelStorage = new SharedTableLabelStorage(dbClient);
        var translator = new SqlQueryTranslator(labelStorage, DefaultConversionService.getSharedInstance());
        var tokenStorage = new RememberMeTokenStorage(dbClient, txManager, labelStorage, translator);
        var registry = new ExtensionStorageRegistry(List.of(tokenStorage));

        @SuppressWarnings("unchecked")
        var snapshots = (ObjectProvider<IndexSnapshotManager>) mock(ObjectProvider.class);
        var schemeManager =
                new DefaultSchemeManager(IndexEngineTestSupport.newIndexEngine(), event -> {}, snapshots, registry);
        schemeManager.register(RememberMeToken.class);
        schemeManager.register(ConfigMap.class);
        var converter = ExtensionConverterTestSupport.newJsonConverter(schemeManager);

        var workDir = Files.createDirectories(tempDir.resolve("workdir"));
        var backupsDir = Files.createDirectories(tempDir.resolve("backups"));
        var haloProperties = mock(HaloProperties.class);
        when(haloProperties.getWorkDir()).thenReturn(workDir);
        var backupRoot = mock(BackupRootGetter.class);
        when(backupRoot.get()).thenReturn(backupsDir);

        var recordStore = new DefaultExtensionRecordStore(
                repository,
                template,
                mock(ReactiveExtensionStoreClient.class),
                converter,
                mock(IndexEngine.class),
                txManager,
                registry);
        var migrationService = new MigrationServiceImpl(
                new IndexSnapshotWriteBarrier(), haloProperties, backupRoot, txManager, recordStore);

        // Seed 1 legacy ConfigMap in `extensions` + 1 relational RememberMeToken in `remember_me_tokens`
        var configMap = new ConfigMap();
        var cmMeta = new Metadata();
        cmMeta.setName("cm-1");
        cmMeta.setCreationTimestamp(Instant.parse("2026-01-01T00:00:00Z"));
        configMap.setMetadata(cmMeta);
        configMap.setData(Map.of("k", "v"));
        var cmStore = converter.convertTo(configMap);
        cmStore.setVersion(null);
        repository.save(cmStore).block();

        var token = new RememberMeToken();
        var tokMeta = new Metadata();
        tokMeta.setName("tok-backup-1");
        tokMeta.setCreationTimestamp(Instant.parse("2026-01-02T00:00:00Z"));
        tokMeta.setLabels(Map.of("env", "prod"));
        token.setMetadata(tokMeta);
        token.setSpec(new RememberMeToken.Spec()
                .setUsername("alice")
                .setSeries("s-backup")
                .setTokenValue("tv-backup")
                .setLastUsed(Instant.parse("2026-01-03T00:00:00Z")));
        tokenStorage.create(token).block();

        // 1. Run backup
        var backup = new Backup();
        var bMeta = new Metadata();
        bMeta.setName("b1");
        backup.setMetadata(bMeta);
        backup.getStatus().setStartTimestamp(Instant.parse("2026-01-04T00:00:00Z"));
        migrationService.backup(backup).block();

        var backupFile = backupsDir.resolve(backup.getStatus().getFilename());
        assertThat(backupFile).exists();

        // 2. Wipe and mutate state (add stale row in remember_me_tokens to verify truncation)
        repository.deleteAll().block();
        tokenStorage.truncateAll().block();
        var stale = new RememberMeToken();
        var staleMeta = new Metadata();
        staleMeta.setName("stale-row");
        staleMeta.setCreationTimestamp(Instant.now());
        stale.setMetadata(staleMeta);
        stale.setSpec(new RememberMeToken.Spec()
                .setUsername("stale")
                .setSeries("s-stale")
                .setTokenValue("tv-stale"));
        tokenStorage.create(stale).block();

        // 3. Restore from backup zip
        var content = DataBufferUtils.read(backupFile, DefaultDataBufferFactory.sharedInstance, 4096);
        migrationService.restore(content, null).block();

        // 4. Verify legacy row restored to `extensions`, relational row restored to `remember_me_tokens` + labels,
        //    and stale row truncated.
        var legacyStores = repository.findAll().collectList().block();
        assertThat(legacyStores).extracting(ExtensionStore::getName).containsExactly("/registry/configmaps/cm-1");

        assertThat(tokenStorage.fetch("stale-row").block()).isNull();
        var restoredToken = tokenStorage.fetch("tok-backup-1").block();
        assertThat(restoredToken).isNotNull();
        assertThat(restoredToken.getSpec().getUsername()).isEqualTo("alice");
        assertThat(restoredToken.getSpec().getSeries()).isEqualTo("s-backup");
        assertThat(restoredToken.getMetadata().getLabels()).containsExactlyEntriesOf(Map.of("env", "prod"));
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
