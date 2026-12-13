package run.halo.app.extension.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

import io.r2dbc.spi.ConnectionFactories;
import io.r2dbc.spi.ConnectionFactory;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.convert.support.DefaultConversionService;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Sort;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.data.r2dbc.mapping.R2dbcMappingContext;
import org.springframework.data.r2dbc.repository.support.R2dbcRepositoryFactory;
import org.springframework.r2dbc.connection.R2dbcTransactionManager;
import org.springframework.r2dbc.core.DatabaseClient;
import run.halo.app.core.extension.RememberMeToken;
import run.halo.app.extension.DefaultSchemeManager;
import run.halo.app.extension.Extension;
import run.halo.app.extension.ExtensionConverter;
import run.halo.app.extension.ExtensionConverterTestSupport;
import run.halo.app.extension.ListOptions;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.PageRequestImpl;
import run.halo.app.extension.ReactiveExtensionClientImpl;
import run.halo.app.extension.Unstructured;
import run.halo.app.extension.Watcher;
import run.halo.app.extension.index.IndexEngine;
import run.halo.app.extension.index.IndexEngineTestSupport;
import run.halo.app.extension.index.IndexSnapshotManager;
import run.halo.app.extension.index.IndexSnapshotWriteBarrier;
import run.halo.app.extension.index.IndexSpecs;
import run.halo.app.extension.index.query.Queries;
import run.halo.app.extension.store.ExtensionStoreRepository;
import run.halo.app.extension.store.ReactiveExtensionStoreClientImpl;
import run.halo.app.infra.exception.DuplicateNameException;
import run.halo.app.security.authentication.rememberme.RememberMeTokenStorage;

/**
 * Dual-engine parity and contract integration test verifying that {@link RelationalExtensionStorage} (backed purely by
 * SQL + {@code extension_labels}) produces identical results to Halo's legacy {@code extensions} + in-memory
 * {@link IndexEngine}, while holding zero in-memory indices and writing zero rows to {@code extensions}.
 */
class RelationalExtensionStorageContractIntegrationTest {

    private EngineHarness legacy;

    private EngineHarness relational;

    private RememberMeTokenStorage relationalStorage;

    private LabelStorageStrategy relationalLabelStorageSpy;

    @BeforeEach
    void setUp() throws IOException {
        legacy = createHarness(false);
        relational = createHarness(true);
    }

    @AfterEach
    void tearDown() {
        legacy.client.destroy();
        relational.client.destroy();
    }

    @Test
    void relationalStorageMustNotRegisterInMemoryIndicesOrWriteToExtensionsTable() {
        // Relational engine must have NO in-memory index for RememberMeToken.
        assertThatThrownBy(() -> relational.indexEngine.getIndicesManager().get(RememberMeToken.class))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("No indices found");

        var created = relational
                .client
                .create(token(
                        "tok-only-sql",
                        "alice",
                        "s-1",
                        "v-1",
                        Instant.parse("2026-01-01T00:00:00Z"),
                        null,
                        Map.of("env", "prod")))
                .block();
        assertThat(created).isNotNull();

        // Zero rows in legacy extensions table.
        Long legacyRows = relational
                .databaseClient
                .sql("SELECT COUNT(*) FROM extensions")
                .map(row -> row.get(0, Long.class))
                .one()
                .block();
        assertThat(legacyRows).isZero();

        // Row present in dedicated table + label table.
        Long tokenRows = relational
                .databaseClient
                .sql("SELECT COUNT(*) FROM remember_me_tokens WHERE name = 'tok-only-sql'")
                .map(row -> row.get(0, Long.class))
                .one()
                .block();
        Long labelRows = relational
                .databaseClient
                .sql("SELECT COUNT(*) FROM extension_labels WHERE resource_name = 'tok-only-sql'")
                .map(row -> row.get(0, Long.class))
                .one()
                .block();
        assertThat(tokenRows).isEqualTo(1L);
        assertThat(labelRows).isEqualTo(1L);
    }

    @Test
    void queryOperatorsLabelsSortingAndPaginationMustMatchLegacyEngine() {
        var t1 = Instant.parse("2026-01-01T10:00:00Z");
        var t2 = Instant.parse("2026-01-02T10:00:00Z");
        var t3 = Instant.parse("2026-01-03T10:00:00Z");

        var fixtures = List.of(
                token("tok-1", "Alice", "series-alpha", "val-1", t1, null, Map.of("env", "prod", "tier", "gold")),
                token("tok-2", "bob", "series-beta", "val-2", t2, "prev-2", Map.of("env", "staging", "tier", "silver")),
                token("tok-3", "alice_2", "series-gamma", "val-3", null, "prev-3", Map.of("env", "prod")),
                token("tok-4", "charlie", "other-delta", "val-4", t3, null, Map.of("region", "us")),
                token("tok-5", "ALICE", "series-epsilon", "val-5", t2, "prev-5", Map.of()));

        for (var fixture : fixtures) {
            legacy.client.create(copyOf(fixture)).block();
            relational.client.create(copyOf(fixture)).block();
        }

        // Soft delete tok-4 in both engines
        var legacyTok4 = legacy.client.get(RememberMeToken.class, "tok-4").block();
        var relTok4 = relational.client.get(RememberMeToken.class, "tok-4").block();
        legacy.client.delete(legacyTok4).block();
        relational.client.delete(relTok4).block();

        var defaultSort = Sort.by(Sort.Order.asc("metadata.name"));

        // 1. All field comparison operators
        assertParity(ListOptions.builder().build(), defaultSort);
        assertParity(
                ListOptions.builder()
                        .andQuery(Queries.equal("spec.username", "bob"))
                        .build(),
                defaultSort);
        assertParity(
                ListOptions.builder()
                        .andQuery(Queries.notEqual("spec.username", "bob"))
                        .build(),
                defaultSort);
        assertParity(
                ListOptions.builder()
                        .andQuery(Queries.in("spec.username", List.of("Alice", "bob")))
                        .build(),
                defaultSort);
        assertParity(
                ListOptions.builder()
                        .andQuery(Queries.in("spec.username", List.of()))
                        .build(),
                defaultSort);
        assertParity(
                ListOptions.builder()
                        .andQuery(Queries.not(Queries.in("spec.username", List.of("Alice", "bob"))))
                        .build(),
                defaultSort);
        assertParity(
                ListOptions.builder()
                        .andQuery(Queries.not(Queries.in("spec.username", List.of())))
                        .build(),
                defaultSort);
        assertParity(
                ListOptions.builder()
                        .andQuery(Queries.lessThan("spec.lastUsed", t2, true))
                        .build(),
                defaultSort);
        assertParity(
                ListOptions.builder()
                        .andQuery(Queries.lessThan("spec.lastUsed", t2, false))
                        .build(),
                defaultSort);
        assertParity(
                ListOptions.builder()
                        .andQuery(Queries.greaterThan("spec.lastUsed", t2, true))
                        .build(),
                defaultSort);
        assertParity(
                ListOptions.builder()
                        .andQuery(Queries.greaterThan("spec.lastUsed", t2, false))
                        .build(),
                defaultSort);
        assertParity(
                ListOptions.builder()
                        .andQuery(Queries.between("spec.lastUsed", t1, true, t2, false))
                        .build(),
                defaultSort);
        assertParity(
                ListOptions.builder()
                        .andQuery(Queries.not(Queries.between("spec.lastUsed", t1, true, t2, true)))
                        .build(),
                defaultSort);
        assertParity(
                ListOptions.builder().andQuery(Queries.isNull("spec.lastUsed")).build(), defaultSort);
        assertParity(
                ListOptions.builder()
                        .andQuery(Queries.not(Queries.isNull("spec.lastUsed")))
                        .build(),
                defaultSort);
        assertParity(
                ListOptions.builder()
                        .andQuery(Queries.isNull("metadata.deletionTimestamp"))
                        .build(),
                defaultSort);
        assertParity(
                ListOptions.builder()
                        .andQuery(Queries.not(Queries.isNull("metadata.deletionTimestamp")))
                        .build(),
                defaultSort);

        // 2. String matching (case sensitivity + LIKE wildcard escaping '_')
        assertParity(
                ListOptions.builder()
                        .andQuery(Queries.contains("spec.username", "alice"))
                        .build(),
                defaultSort);
        assertParity(
                ListOptions.builder()
                        .andQuery(Queries.not(Queries.contains("spec.username", "alice")))
                        .build(),
                defaultSort);
        assertParity(
                ListOptions.builder()
                        .andQuery(Queries.contains("spec.username", "alice_"))
                        .build(),
                defaultSort);
        assertParity(
                ListOptions.builder()
                        .andQuery(Queries.startsWith("spec.series", "series-"))
                        .build(),
                defaultSort);
        assertParity(
                ListOptions.builder()
                        .andQuery(Queries.startsWith("spec.username", "Al"))
                        .build(),
                defaultSort);
        assertParity(
                ListOptions.builder()
                        .andQuery(Queries.not(Queries.startsWith("spec.series", "series-")))
                        .build(),
                defaultSort);
        assertParity(
                ListOptions.builder()
                        .andQuery(Queries.endsWith("spec.series", "ALPHA"))
                        .build(),
                defaultSort);
        assertParity(
                ListOptions.builder()
                        .andQuery(Queries.not(Queries.endsWith("spec.series", "alpha")))
                        .build(),
                defaultSort);

        // 3. All/None & nested boolean logic (AND / OR / NOT)
        assertParity(
                ListOptions.builder().andQuery(Queries.all("spec.lastUsed")).build(), defaultSort);
        assertParity(
                ListOptions.builder()
                        .andQuery(Queries.not(Queries.all("spec.lastUsed")))
                        .build(),
                defaultSort);
        assertParity(
                ListOptions.builder()
                        .andQuery(Queries.and(
                                Queries.or(
                                        Queries.equal("spec.username", "Alice"), Queries.equal("spec.username", "bob")),
                                Queries.isNull("metadata.deletionTimestamp")))
                        .build(),
                defaultSort);
        assertParity(
                ListOptions.builder()
                        .andQuery(Queries.not(Queries.and(
                                Queries.equal("spec.username", "Alice"), Queries.equal("spec.series", "series-alpha"))))
                        .build(),
                defaultSort);

        // 4. All 6 LabelSelector conditions + combined with FieldSelector
        assertParity(ListOptions.builder().labelSelector().exists("env").end().build(), defaultSort);
        assertParity(
                ListOptions.builder().labelSelector().notExists("env").end().build(), defaultSort);
        assertParity(
                ListOptions.builder().labelSelector().eq("env", "prod").end().build(), defaultSort);
        assertParity(
                ListOptions.builder().labelSelector().notEq("env", "prod").end().build(), defaultSort);
        assertParity(
                ListOptions.builder()
                        .labelSelector()
                        .in("env", "prod", "staging")
                        .end()
                        .build(),
                defaultSort);
        assertParity(
                ListOptions.builder().labelSelector().notIn("env", "prod").end().build(), defaultSort);
        assertParity(
                ListOptions.builder()
                        .labelSelector()
                        .eq("env", "prod")
                        .exists("tier")
                        .end()
                        .andQuery(Queries.startsWith("spec.series", "series-"))
                        .build(),
                defaultSort);

        // 5. Multi-column sorting with nullable column (NULLS FIRST ASC / NULLS LAST DESC)
        assertParity(
                ListOptions.builder().build(),
                Sort.by(Sort.Order.asc("spec.lastUsed"), Sort.Order.desc("spec.username")));
        assertParity(
                ListOptions.builder().build(),
                Sort.by(Sort.Order.desc("spec.lastUsed"), Sort.Order.asc("metadata.name")));

        // 6. Pagination, listNamesBy, listTopNames, countBy, pageSize <= 0
        var pageSort = Sort.by(Sort.Order.desc("spec.lastUsed"), Sort.Order.asc("metadata.name"));
        for (int pageNum = 1; pageNum <= 3; pageNum++) {
            var pageReq = PageRequestImpl.of(pageNum, 2, pageSort);
            var legacyPage = legacy.client
                    .listBy(RememberMeToken.class, ListOptions.builder().build(), pageReq)
                    .block();
            var relPage = relational
                    .client
                    .listBy(RememberMeToken.class, ListOptions.builder().build(), pageReq)
                    .block();
            assertThat(relPage.getTotal()).isEqualTo(legacyPage.getTotal());
            assertThat(relPage.getItems().stream()
                            .map(e -> e.getMetadata().getName())
                            .toList())
                    .containsExactlyElementsOf(legacyPage.getItems().stream()
                            .map(e -> e.getMetadata().getName())
                            .toList());

            var legacyNamesPage = legacy.client
                    .listNamesBy(RememberMeToken.class, ListOptions.builder().build(), pageReq)
                    .block();
            var relNamesPage = relational
                    .client
                    .listNamesBy(RememberMeToken.class, ListOptions.builder().build(), pageReq)
                    .block();
            assertThat(relNamesPage.getTotal()).isEqualTo(legacyNamesPage.getTotal());
            assertThat(relNamesPage.getItems()).containsExactlyElementsOf(legacyNamesPage.getItems());
        }

        // pageSize <= 0 returns all
        var unpaged = PageRequestImpl.of(1, 0, pageSort);
        assertThat(relational
                        .client
                        .listNamesBy(RememberMeToken.class, null, unpaged)
                        .block()
                        .getItems())
                .containsExactlyElementsOf(legacy.client
                        .listNamesBy(RememberMeToken.class, null, unpaged)
                        .block()
                        .getItems());

        // listTopNames
        assertThat(relational
                        .client
                        .listTopNames(RememberMeToken.class, null, pageSort, 3)
                        .collectList()
                        .block())
                .containsExactlyElementsOf(legacy.client
                        .listTopNames(RememberMeToken.class, null, pageSort, 3)
                        .collectList()
                        .block());
    }

    @Test
    void crudOptimisticLockingGenerateNameLabelsWatchersAndHardDelete() {
        var addedNames = new ArrayList<String>();
        var updatedNames = new ArrayList<String>();
        var deletedNames = new ArrayList<String>();
        relational.client.watch(new Watcher() {
            @Override
            public void onAdd(Extension extension) {
                addedNames.add(extension.getMetadata().getName());
            }

            @Override
            public void onUpdate(Extension oldExtension, Extension newExtension) {
                updatedNames.add(newExtension.getMetadata().getName());
            }

            @Override
            public void onDelete(Extension extension) {
                deletedNames.add(extension.getMetadata().getName());
            }

            @Override
            public void dispose() {}

            @Override
            public boolean isDisposed() {
                return false;
            }
        });

        // 1. Create with generateName + labels + annotations + finalizers
        var genToken = new RememberMeToken();
        var meta = new Metadata();
        meta.setGenerateName("rmt-");
        meta.setLabels(Map.of("k1", "v1", "k2", "v2"));
        meta.setAnnotations(Map.of("note", "initial"));
        meta.setFinalizers(Set.of("test-finalizer"));
        genToken.setMetadata(meta);
        genToken.setSpec(new RememberMeToken.Spec()
                .setUsername("john")
                .setSeries("s-gen")
                .setTokenValue("tv-1")
                .setLastUsed(Instant.parse("2026-03-01T00:00:00Z")));

        var created = relational.client.create(genToken).block();
        assertThat(created).isNotNull();
        var generatedName = created.getMetadata().getName();
        assertThat(generatedName).startsWith("rmt-");
        assertThat(created.getMetadata().getVersion()).isEqualTo(0L);
        assertThat(created.getMetadata().getCreationTimestamp()).isNotNull();
        assertThat(addedNames).containsExactly(generatedName);

        // 2. Duplicate name fails with DuplicateNameException
        assertThatThrownBy(() -> relational.client.create(copyOf(created)).block())
                .isInstanceOf(DuplicateNameException.class);

        // 3. No-op update skips version bump & watcher
        var unchanged = relational.client.update(copyOf(created)).block();
        assertThat(unchanged.getMetadata().getVersion()).isEqualTo(0L);
        assertThat(updatedNames).isEmpty();

        // 3b. Identical content with a stale version is not a no-op
        var staleSameContent = copyOf(created);
        staleSameContent.getMetadata().setVersion(99L);
        assertThatThrownBy(() -> relational.client.update(staleSameContent).block())
                .isInstanceOf(OptimisticLockingFailureException.class);
        assertThat(updatedNames).isEmpty();
        assertThat(relational
                        .client
                        .get(RememberMeToken.class, generatedName)
                        .block()
                        .getMetadata()
                        .getVersion())
                .isEqualTo(0L);

        // 4. Real update increments version, replaces labels, triggers watcher
        var toUpdate = copyOf(created);
        toUpdate.getMetadata().setLabels(Map.of("k1", "v1-updated", "k3", "v3"));
        toUpdate.getSpec().setTokenValue("tv-2");
        toUpdate.getSpec().setPreviousTokenValue("tv-1");
        var updated = relational.client.update(toUpdate).block();
        assertThat(updated.getMetadata().getVersion()).isEqualTo(1L);
        assertThat(updatedNames).containsExactly(generatedName);

        var fetched =
                relational.client.get(RememberMeToken.class, generatedName).block();
        assertThat(fetched.getMetadata().getLabels())
                .containsExactlyInAnyOrderEntriesOf(Map.of("k1", "v1-updated", "k3", "v3"));
        assertThat(fetched.getMetadata().getAnnotations()).containsExactlyEntriesOf(Map.of("note", "initial"));
        assertThat(fetched.getMetadata().getFinalizers()).containsExactly("test-finalizer");
        assertThat(fetched.getSpec().getTokenValue()).isEqualTo("tv-2");
        assertThat(fetched.getSpec().getPreviousTokenValue()).isEqualTo("tv-1");

        // 5. Stale version fails with OptimisticLockingFailureException
        var stale = copyOf(created);
        stale.getSpec().setTokenValue("stale-val");
        assertThatThrownBy(() -> relational.client.update(stale).block())
                .isInstanceOf(OptimisticLockingFailureException.class);

        // 6. Soft delete sets deletionTimestamp and fires watcher
        var softDeleted = relational.client.delete(fetched).block();
        assertThat(softDeleted.getMetadata().getDeletionTimestamp()).isNotNull();
        assertThat(deletedNames).containsExactly(generatedName);

        // 7. Hard delete removes both main row and extension_labels rows
        relationalStorage
                .hardDelete(generatedName, softDeleted.getMetadata().getVersion())
                .block();
        assertThat(relational.client.fetch(RememberMeToken.class, generatedName).block())
                .isNull();
        Long remainingLabels = relational
                .databaseClient
                .sql("SELECT COUNT(*) FROM extension_labels WHERE resource_name = :name")
                .bind("name", generatedName)
                .map(row -> row.get(0, Long.class))
                .one()
                .block();
        assertThat(remainingLabels).isZero();
    }

    @Test
    void labelWritesShouldSkipDeleteOnCreateAndSkipReplaceWhenLabelsUnchanged() {
        var initial = token(
                "tok-label-opt",
                "alice",
                "s-opt",
                "v-1",
                Instant.parse("2026-04-01T00:00:00Z"),
                null,
                Map.of("env", "prod"));

        // 1. Create uses insertLabels directly (no redundant DELETE)
        var created = relational.client.create(initial).block();
        assertThat(created).isNotNull();
        verify(relationalLabelStorageSpy).insertLabels(anyString(), anyString(), any());
        verify(relationalLabelStorageSpy, never()).deleteLabels(anyString(), anyString());
        verify(relationalLabelStorageSpy, never()).replaceLabels(anyString(), anyString(), any());

        // 2. Update with unchanged labels skips replaceLabels entirely
        clearInvocations(relationalLabelStorageSpy);
        var rotated = copyOf(created);
        rotated.getSpec().setPreviousTokenValue("v-1");
        rotated.getSpec().setTokenValue("v-2");
        var updated1 = relational.client.update(rotated).block();
        assertThat(updated1.getMetadata().getVersion()).isEqualTo(1L);
        verify(relationalLabelStorageSpy, never()).replaceLabels(anyString(), anyString(), any());
        verify(relationalLabelStorageSpy, never()).deleteLabels(anyString(), anyString());

        // 3. Soft delete also skips replaceLabels
        clearInvocations(relationalLabelStorageSpy);
        var deleted = relational.client.delete(copyOf(updated1)).block();
        assertThat(deleted.getMetadata().getDeletionTimestamp()).isNotNull();
        verify(relationalLabelStorageSpy, never()).replaceLabels(anyString(), anyString(), any());
        verify(relationalLabelStorageSpy, never()).deleteLabels(anyString(), anyString());

        // 4. Update with changed labels calls replaceLabels
        clearInvocations(relationalLabelStorageSpy);
        var relabeled = copyOf(deleted);
        relabeled.getMetadata().setLabels(Map.of("env", "staging"));
        relational.client.update(relabeled).block();
        verify(relationalLabelStorageSpy).replaceLabels(anyString(), anyString(), any());
    }

    private void assertParity(ListOptions options, Sort sort) {
        var legacyNames = legacy.client
                .listAllNames(RememberMeToken.class, options, sort)
                .collectList()
                .block();
        var relNames = relational
                .client
                .listAllNames(RememberMeToken.class, options, sort)
                .collectList()
                .block();
        assertThat(relNames)
                .as("listAllNames parity for options=%s, sort=%s", options, sort)
                .containsExactlyElementsOf(legacyNames);

        var legacyEntities = legacy.client
                .listAll(RememberMeToken.class, options, sort)
                .collectList()
                .block();
        var relEntities = relational
                .client
                .listAll(RememberMeToken.class, options, sort)
                .collectList()
                .block();
        assertThat(relEntities.stream().map(e -> e.getMetadata().getName()).toList())
                .as("listAll parity for options=%s, sort=%s", options, sort)
                .containsExactlyElementsOf(legacyEntities.stream()
                        .map(e -> e.getMetadata().getName())
                        .toList());

        var legacyCount = legacy.client.countBy(RememberMeToken.class, options).block();
        var relCount = relational.client.countBy(RememberMeToken.class, options).block();
        assertThat(relCount).as("countBy parity for options=%s", options).isEqualTo(legacyCount);
    }

    private EngineHarness createHarness(boolean useRelational) throws IOException {
        ConnectionFactory factory = ConnectionFactories.get(
                "r2dbc:h2:mem:///contract-" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1");
        var template = new R2dbcEntityTemplate(factory);
        ((R2dbcMappingContext) template.getConverter().getMappingContext()).setForceQuote(false);
        var dbClient = template.getDatabaseClient();
        executeSqlScript(dbClient, "schema-h2.sql");

        var txManager = new R2dbcTransactionManager(factory);
        var repository = new R2dbcRepositoryFactory(template).getRepository(ExtensionStoreRepository.class);
        var storeClient = new ReactiveExtensionStoreClientImpl(repository, template, new IndexSnapshotWriteBarrier());
        var indexEngine = IndexEngineTestSupport.newIndexEngine();

        ExtensionStorageRegistry registry;
        if (useRelational) {
            var labelStorage = spy(new SharedTableLabelStorage(dbClient));
            relationalLabelStorageSpy = labelStorage;
            var translator = new SqlQueryTranslator(labelStorage, DefaultConversionService.getSharedInstance());
            relationalStorage = new RememberMeTokenStorage(dbClient, txManager, labelStorage, translator);
            registry = new ExtensionStorageRegistry(List.of(relationalStorage));
        } else {
            registry = ExtensionStorageRegistry.empty();
        }

        @SuppressWarnings("unchecked")
        var snapshots = (ObjectProvider<IndexSnapshotManager>) mock(ObjectProvider.class);
        var schemeManager = new DefaultSchemeManager(indexEngine, event -> {}, snapshots, registry);
        if (useRelational) {
            schemeManager.register(RememberMeToken.class);
        } else {
            schemeManager.register(RememberMeToken.class, specs -> {
                specs.add(IndexSpecs.<RememberMeToken, String>single("spec.username", String.class)
                        .indexFunc(t -> t.getSpec().getUsername())
                        .nullable(false));
                specs.add(IndexSpecs.<RememberMeToken, String>single("spec.series", String.class)
                        .indexFunc(t -> t.getSpec().getSeries())
                        .nullable(false));
                specs.add(IndexSpecs.<RememberMeToken, String>single("spec.tokenValue", String.class)
                        .indexFunc(t -> t.getSpec().getTokenValue())
                        .nullable(false));
                specs.add(IndexSpecs.<RememberMeToken, Instant>single("spec.lastUsed", Instant.class)
                        .indexFunc(t -> t.getSpec().getLastUsed())
                        .nullable(true));
                specs.add(IndexSpecs.<RememberMeToken, String>single("spec.previousTokenValue", String.class)
                        .indexFunc(t -> t.getSpec().getPreviousTokenValue())
                        .nullable(true));
            });
        }
        ExtensionConverter converter = ExtensionConverterTestSupport.newJsonConverter(schemeManager);
        var client = new ReactiveExtensionClientImpl(
                storeClient, converter, schemeManager, Unstructured.OBJECT_MAPPER, indexEngine, txManager, registry);
        return new EngineHarness(client, indexEngine, dbClient);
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

    private static RememberMeToken token(
            String name,
            String username,
            String series,
            String tokenValue,
            Instant lastUsed,
            String previousTokenValue,
            Map<String, String> labels) {
        var token = new RememberMeToken();
        var metadata = new Metadata();
        metadata.setName(name);
        if (!labels.isEmpty()) {
            metadata.setLabels(labels);
        }
        token.setMetadata(metadata);
        token.setSpec(new RememberMeToken.Spec()
                .setUsername(username)
                .setSeries(series)
                .setTokenValue(tokenValue)
                .setLastUsed(lastUsed)
                .setPreviousTokenValue(previousTokenValue));
        return token;
    }

    private static RememberMeToken copyOf(RememberMeToken src) {
        return Unstructured.OBJECT_MAPPER.convertValue(src, RememberMeToken.class);
    }

    private record EngineHarness(
            ReactiveExtensionClientImpl client, IndexEngine indexEngine, DatabaseClient databaseClient) {}
}
