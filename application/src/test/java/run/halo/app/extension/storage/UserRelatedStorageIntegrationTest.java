package run.halo.app.extension.storage;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static run.halo.app.extension.index.query.Queries.equal;
import static run.halo.app.extension.index.query.Queries.in;
import static run.halo.app.extension.index.query.Queries.notEqual;

import io.r2dbc.spi.ConnectionFactories;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.convert.support.DefaultConversionService;
import org.springframework.core.io.ClassPathResource;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.Sort;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.data.r2dbc.mapping.R2dbcMappingContext;
import org.springframework.r2dbc.connection.R2dbcTransactionManager;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.transaction.ReactiveTransactionManager;
import run.halo.app.core.extension.Device;
import run.halo.app.core.extension.RoleBinding;
import run.halo.app.core.extension.User;
import run.halo.app.core.extension.UserConnection;
import run.halo.app.core.user.service.RoleBindingStorage;
import run.halo.app.core.user.service.UserStorage;
import run.halo.app.extension.DefaultSchemeManager;
import run.halo.app.extension.ExtensionConverter;
import run.halo.app.extension.ExtensionConverterTestSupport;
import run.halo.app.extension.ListOptions;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.MetadataOperator;
import run.halo.app.extension.ReactiveExtensionClient;
import run.halo.app.extension.ReactiveExtensionClientImpl;
import run.halo.app.extension.SchemeManager;
import run.halo.app.extension.Unstructured;
import run.halo.app.extension.index.IndexEngineTestSupport;
import run.halo.app.extension.index.IndexSnapshotManager;
import run.halo.app.extension.index.IndexSnapshotWriteBarrier;
import run.halo.app.extension.index.IndexSpecs;
import run.halo.app.extension.store.ExtensionStore;
import run.halo.app.extension.store.ExtensionStoreRepository;
import run.halo.app.extension.store.ReactiveExtensionStoreClientImpl;
import run.halo.app.infra.utils.JacksonUtils;
import run.halo.app.security.PersonalAccessToken;
import run.halo.app.security.PersonalAccessTokenStorage;
import run.halo.app.security.authentication.oauth2.UserConnectionStorage;
import run.halo.app.security.device.DeviceStorage;
import tools.jackson.core.type.TypeReference;

/**
 * Query parity and round-trip coverage for the user-related relational storages.
 *
 * <p>The legacy engine is the oracle for the indexes that are not plain columns: lowercased email, null
 * {@code disabled} meaning false, and the {@code roles} / {@code subjects} multi-value indexes.
 */
class UserRelatedStorageIntegrationTest {

    private static final Sort BY_NAME = Sort.by(Sort.Order.asc("metadata.name"));

    @Test
    void userAndRoleBindingQueriesMatchTheInMemoryIndex() throws IOException {
        var legacy = harness(false);
        var relational = harness(true);

        legacy.client.create(alice()).block();
        legacy.client.create(bob()).block();
        legacy.client.create(carol()).block();
        legacy.client.create(RoleBinding.create("alice", "guest")).block();
        relational.client.create(alice()).block();
        relational.client.create(bob()).block();
        relational.client.create(carol()).block();
        relational.client.create(RoleBinding.create("alice", "guest")).block();

        assertParity(legacy, relational, User.class, emailQuery("alice@example.com"));
        assertParity(legacy, relational, User.class, emailQuery("Alice@Example.com"));
        assertParity(
                legacy,
                relational,
                User.class,
                ListOptions.builder().andQuery(in("roles", "guest")).build());
        assertParity(
                legacy,
                relational,
                User.class,
                ListOptions.builder()
                        .andQuery(in("roles", List.of("guest", "author")))
                        .build());
        assertParity(
                legacy,
                relational,
                User.class,
                ListOptions.builder().andQuery(notEqual("roles", "guest")).build());
        assertParity(
                legacy,
                relational,
                User.class,
                ListOptions.builder().andQuery(equal("spec.disabled", false)).build());
        assertParity(
                legacy,
                relational,
                User.class,
                ListOptions.builder().andQuery(equal("spec.disabled", true)).build());
        assertParity(
                legacy,
                relational,
                User.class,
                ListOptions.builder()
                        .labelSelector()
                        .eq(User.HIDDEN_USER_LABEL, "true")
                        .end()
                        .build());
        assertParity(
                legacy,
                relational,
                RoleBinding.class,
                ListOptions.builder().andQuery(in("subjects", "User/alice")).build());
        assertParity(
                legacy,
                relational,
                RoleBinding.class,
                ListOptions.builder().andQuery(equal("roleRef.name", "guest")).build());

        var storedAlice = relational.client.fetch(User.class, "alice").block();
        assertThat(storedAlice).isNotNull();
        assertThat(storedAlice.getSpec().getEmail()).isEqualTo("Alice@Example.com");
        assertThat(storedAlice.getSpec().getPassword()).isEqualTo("encoded-password");
        assertThat(storedAlice.getSpec().getDisabled()).isNull();
        assertThat(storedAlice.getStatus().getPermalink()).isEqualTo("/authors/alice");
        assertThat(storedAlice.getMetadata().getAnnotations().get(User.ROLE_NAMES_ANNO))
                .contains("guest");

        var legacyAlice = legacy.client.fetch(User.class, "alice").block();
        legacyAlice.getMetadata().getAnnotations().put(User.ROLE_NAMES_ANNO, "[\"editor\"]");
        storedAlice.getMetadata().getAnnotations().put(User.ROLE_NAMES_ANNO, "[\"editor\"]");
        legacy.client.update(legacyAlice).block();
        relational.client.update(storedAlice).block();
        assertParity(
                legacy,
                relational,
                User.class,
                ListOptions.builder().andQuery(in("roles", "editor")).build());
        assertParity(
                legacy,
                relational,
                User.class,
                ListOptions.builder().andQuery(in("roles", "guest")).build());
    }

    @Test
    void satelliteRecordsRoundTripAndAreQueryable() throws IOException {
        var relational = harness(true);
        relational.client.create(connection()).block();
        relational.client.create(token()).block();
        relational.client.create(device()).block();

        var connections = relational
                .client
                .listAll(
                        UserConnection.class,
                        ListOptions.builder()
                                .andQuery(equal("spec.registrationId", "github"))
                                .andQuery(equal("spec.providerUserId", "99"))
                                .build(),
                        BY_NAME)
                .collectList()
                .block();
        assertThat(connections)
                .extracting(connection -> connection.getSpec().getUsername())
                .containsExactly("alice");

        var tokens = relational
                .client
                .listAll(
                        PersonalAccessToken.class,
                        ListOptions.builder()
                                .andQuery(equal("spec.username", "alice"))
                                .build(),
                        BY_NAME)
                .collectList()
                .block();
        assertThat(tokens).hasSize(1);
        assertThat(tokens.getFirst().getSpec().getRoles()).containsExactly("post:manage");
        assertThat(tokens.getFirst().getSpec().getScopes()).containsExactly("read");
        assertThat(tokens.getFirst().getSpec().getTokenId()).isEqualTo("token-id");

        var devices = relational
                .client
                .listAll(
                        Device.class,
                        ListOptions.builder()
                                .andQuery(equal("spec.principalName", "alice"))
                                .build(),
                        BY_NAME)
                .collectList()
                .block();
        assertThat(devices).hasSize(1);
        assertThat(devices.getFirst().getStatus().getBrowser()).isEqualTo("Firefox");
        assertThat(devices.getFirst().getStatus().getOs()).isEqualTo("Linux");
    }

    @Test
    void migratesLegacyUserRowsAndRoleProjection() throws IOException {
        var relational = harness(true);
        var alice = alice();
        alice.getMetadata().setCreationTimestamp(Instant.parse("2026-03-01T00:00:00Z"));
        var store = relational.converter.convertTo(alice);
        store.setVersion(null);
        relational.repository.save(store).block();
        relational
                .repository
                .save(new ExtensionStore("/registry/configmaps/keep-me", "{}".getBytes(StandardCharsets.UTF_8)))
                .block();

        new ExtensionDataMigrationCoordinator(
                        relational.registry, relational.storeClient, relational.converter, relational.dbClient, true, 1)
                .migrateAll()
                .block();

        var migrated = relational.client.fetch(User.class, "alice").block();
        assertThat(migrated).isNotNull();
        assertThat(migrated.getSpec().getEmail()).isEqualTo("Alice@Example.com");
        assertThat(migrated.getMetadata().getAnnotations().get(User.ROLE_NAMES_ANNO))
                .contains("guest");
        assertThat(relational
                        .client
                        .listAllNames(
                                User.class,
                                ListOptions.builder()
                                        .andQuery(in("roles", "guest"))
                                        .build(),
                                BY_NAME)
                        .collectList()
                        .block())
                .containsExactly("alice");
        assertThat(relational
                        .repository
                        .findAll()
                        .map(ExtensionStore::getName)
                        .collectList()
                        .block())
                .containsExactly("/registry/configmaps/keep-me");
    }

    @Test
    void onlyStatusChangeIsDetectedForUserAndDevice() {
        var users = new UserStorage(
                mock(DatabaseClient.class),
                mock(ReactiveTransactionManager.class),
                mock(LabelStorageStrategy.class),
                mock(SqlQueryTranslator.class));
        var before = alice();
        before.getMetadata().setVersion(1L);
        var statusOnly = alice();
        statusOnly.getMetadata().setVersion(1L);
        statusOnly.getStatus().setPermalink("/authors/alice-2");
        var specChange = alice();
        specChange.getMetadata().setVersion(1L);
        specChange.getSpec().setBio("changed");
        assertThat(users.isOnlyStatusChanged(before, before)).isFalse();
        assertThat(users.isOnlyStatusChanged(before, statusOnly)).isTrue();
        assertThat(users.isOnlyStatusChanged(before, specChange)).isFalse();

        // Empty vs null labels/finalizers must still count as metadata-equal for status-only detection.
        var emptyMetadataStatusOnly = alice();
        emptyMetadataStatusOnly.getMetadata().setVersion(1L);
        emptyMetadataStatusOnly.getMetadata().setLabels(new HashMap<>());
        emptyMetadataStatusOnly.getMetadata().setFinalizers(new HashSet<>());
        emptyMetadataStatusOnly.getStatus().setPermalink("/authors/alice-3");
        assertThat(users.isOnlyStatusChanged(before, emptyMetadataStatusOnly)).isTrue();

        var devices = new DeviceStorage(
                mock(DatabaseClient.class),
                mock(ReactiveTransactionManager.class),
                mock(LabelStorageStrategy.class),
                mock(SqlQueryTranslator.class));
        var device = device();
        device.getMetadata().setVersion(3L);
        var deviceStatus = device();
        deviceStatus.getMetadata().setVersion(3L);
        deviceStatus.getStatus().setBrowser("Chrome");
        var deviceSpec = device();
        deviceSpec.getMetadata().setVersion(3L);
        deviceSpec.getSpec().setIpAddress("10.0.0.8");
        assertThat(devices.isOnlyStatusChanged(device, device)).isFalse();
        assertThat(devices.isOnlyStatusChanged(device, deviceStatus)).isTrue();
        assertThat(devices.isOnlyStatusChanged(device, deviceSpec)).isFalse();
    }

    @Test
    void softDeleteSyncsMutatedMultiValueProjection() throws IOException {
        var relational = harness(true);
        var created =
                relational.client.create(RoleBinding.create("alice", "guest")).block();
        assertThat(created).isNotNull();

        // Mirror UserReconciler/UserServiceImpl: remove last subject in memory and soft-delete the binding.
        created.getSubjects().clear();
        relational.client.delete(created).block();

        assertThat(relational
                        .client
                        .listAllNames(
                                RoleBinding.class,
                                ListOptions.builder()
                                        .andQuery(in("subjects", "User/alice"))
                                        .build(),
                                BY_NAME)
                        .collectList()
                        .block())
                .isEmpty();
    }

    @Test
    void fetchHandlesBlankNameAndUpdateTreatsEmptyMetadataCollectionsAsUnchanged() throws IOException {
        var relational = harness(true);
        assertThat(relational.client.fetch(User.class, null).block()).isNull();
        assertThat(relational.client.fetch(User.class, "   ").block()).isNull();

        var created = relational
                .client
                .create(namedUser("dave", "Dave", "dave@example.com", null))
                .block();
        assertThat(created).isNotNull();
        assertThat(created.getMetadata().getVersion()).isEqualTo(0L);

        // Setting empty maps/sets that serialize to NULL must not trigger a spurious version bump.
        created.getMetadata().setAnnotations(new HashMap<>());
        created.getMetadata().setLabels(new HashMap<>());
        created.getMetadata().setFinalizers(new HashSet<>());
        var afterNoOp = relational.client.update(created).block();
        assertThat(afterNoOp).isNotNull();
        assertThat(afterNoOp.getMetadata().getVersion()).isEqualTo(0L);
    }

    @Test
    void hardDeleteRejectsStaleVersionAndHandlesMissingRows() throws IOException {
        var relational = harness(true);
        var storage = relational.registry.find(User.class).orElseThrow();
        var created = relational.client.create(alice()).block();
        assertThat(created).isNotNull();
        created.getSpec().setBio("updated");
        var updated = relational.client.update(created).block();
        assertThat(updated.getMetadata().getVersion()).isEqualTo(1L);

        assertThatThrownBy(() -> storage.hardDelete("alice", 0L).block())
                .isInstanceOf(OptimisticLockingFailureException.class);
        assertThat(relational.client.fetch(User.class, "alice").block()).isNotNull();

        storage.hardDelete("alice", 1L).block();
        assertThat(relational.client.fetch(User.class, "alice").block()).isNull();

        // Deleting an already-absent row with any version is idempotent.
        storage.hardDelete("alice", 1L).block();
    }

    @Test
    void importsRecordsWithNullSpecWithoutFailing() throws IOException {
        var relational = harness(true);

        var connection = new UserConnection();
        connection.setMetadata(new Metadata());
        connection.getMetadata().setName("conn-null-spec");
        relational
                .registry
                .find(UserConnection.class)
                .orElseThrow()
                .importBatch(List.of(connection))
                .block();
        assertThat(relational
                        .client
                        .fetch(UserConnection.class, "conn-null-spec")
                        .block())
                .isNotNull();

        var device = new Device();
        device.setMetadata(new Metadata());
        device.getMetadata().setName("device-null-spec");
        relational
                .registry
                .find(Device.class)
                .orElseThrow()
                .importBatch(List.of(device))
                .block();
        assertThat(relational.client.fetch(Device.class, "device-null-spec").block())
                .isNotNull();
    }

    private static void assertParity(
            Harness legacy,
            Harness relational,
            Class<? extends run.halo.app.extension.Extension> type,
            ListOptions options) {
        var legacyNames =
                legacy.client.listAllNames(type, options, BY_NAME).collectList().block();
        var relationalNames = relational
                .client
                .listAllNames(type, options, BY_NAME)
                .collectList()
                .block();
        assertThat(relationalNames)
                .as("names for %s %s", type.getSimpleName(), options)
                .containsExactlyElementsOf(legacyNames);
    }

    private static ListOptions emailQuery(String email) {
        return ListOptions.builder().andQuery(equal("spec.email", email)).build();
    }

    private static User alice() {
        var user = namedUser("alice", "Alice", "Alice@Example.com", null);
        user.getMetadata().setAnnotations(new HashMap<>(Map.of(User.ROLE_NAMES_ANNO, "[\"guest\"]")));
        user.getSpec().setPassword("encoded-password");
        user.getSpec().setBio("hello");
        user.getStatus().setPermalink("/authors/alice");
        return user;
    }

    private static User bob() {
        var user = namedUser("bob", "Bob", "bob@example.com", false);
        user.getMetadata().setAnnotations(new HashMap<>(Map.of(User.ROLE_NAMES_ANNO, "[\"author\"]")));
        return user;
    }

    private static User carol() {
        var user = namedUser("carol", "Carol", "carol@example.com", true);
        user.getMetadata().setLabels(Map.of(User.HIDDEN_USER_LABEL, "true"));
        return user;
    }

    private static User namedUser(String name, String displayName, String email, Boolean disabled) {
        var user = new User();
        user.setMetadata(new Metadata());
        user.getMetadata().setName(name);
        user.getSpec().setDisplayName(displayName);
        user.getSpec().setEmail(email);
        user.getSpec().setEmailVerified(true);
        user.getSpec().setDisabled(disabled);
        return user;
    }

    private static UserConnection connection() {
        var connection = new UserConnection();
        connection.setMetadata(new Metadata());
        connection.getMetadata().setName("github-alice");
        var spec = new UserConnection.UserConnectionSpec();
        spec.setRegistrationId("github");
        spec.setUsername("alice");
        spec.setProviderUserId("99");
        spec.setUpdatedAt(Instant.parse("2026-01-01T00:00:00Z"));
        connection.setSpec(spec);
        return connection;
    }

    private static PersonalAccessToken token() {
        var token = new PersonalAccessToken();
        token.setMetadata(new Metadata());
        token.getMetadata().setName("pat-alice");
        token.getSpec().setName("laptop");
        token.getSpec().setUsername("alice");
        token.getSpec().setTokenId("token-id");
        token.getSpec().setRoles(List.of("post:manage"));
        token.getSpec().setScopes(List.of("read"));
        return token;
    }

    private static Device device() {
        var device = new Device();
        device.setMetadata(new Metadata());
        device.getMetadata().setName("device-alice");
        var spec = new Device.Spec();
        spec.setSessionId("session-1");
        spec.setPrincipalName("alice");
        spec.setIpAddress("127.0.0.1");
        device.setSpec(spec);
        device.getStatus().setBrowser("Firefox");
        device.getStatus().setOs("Linux");
        return device;
    }

    private static Harness harness(boolean relational) throws IOException {
        var factory =
                ConnectionFactories.get("r2dbc:h2:mem:///users-" + UUID.randomUUID() + ";MODE=MySQL;DB_CLOSE_DELAY=-1");
        var template = new R2dbcEntityTemplate(factory);
        ((R2dbcMappingContext) template.getConverter().getMappingContext()).setForceQuote(false);
        var dbClient = template.getDatabaseClient();
        executeSqlScript(dbClient, "schema-h2.sql");
        var txManager = new R2dbcTransactionManager(factory);
        var repository = new org.springframework.data.r2dbc.repository.support.R2dbcRepositoryFactory(template)
                .getRepository(ExtensionStoreRepository.class);
        var storeClient = new ReactiveExtensionStoreClientImpl(repository, template, new IndexSnapshotWriteBarrier());
        var labelStorage = new SharedTableLabelStorage(dbClient);
        var translator = new SqlQueryTranslator(labelStorage, DefaultConversionService.getSharedInstance());
        ExtensionStorageRegistry registry;
        if (relational) {
            registry = new ExtensionStorageRegistry(List.of(
                    new UserStorage(dbClient, txManager, labelStorage, translator),
                    new RoleBindingStorage(dbClient, txManager, labelStorage, translator),
                    new UserConnectionStorage(dbClient, txManager, labelStorage, translator),
                    new PersonalAccessTokenStorage(dbClient, txManager, labelStorage, translator),
                    new DeviceStorage(dbClient, txManager, labelStorage, translator)));
        } else {
            registry = ExtensionStorageRegistry.empty();
        }

        @SuppressWarnings("unchecked")
        var snapshots = (ObjectProvider<IndexSnapshotManager>) mock(ObjectProvider.class);
        var indexEngine = IndexEngineTestSupport.newIndexEngine();
        var schemeManager = new DefaultSchemeManager(indexEngine, event -> {}, snapshots, registry);
        if (relational) {
            schemeManager.register(User.class);
            schemeManager.register(RoleBinding.class);
            schemeManager.register(UserConnection.class);
            schemeManager.register(PersonalAccessToken.class);
            schemeManager.register(Device.class);
        } else {
            registerLegacyUserIndexes(schemeManager);
            registerLegacyRoleBindingIndexes(schemeManager);
        }
        var converter = ExtensionConverterTestSupport.newJsonConverter(schemeManager);
        var client = new ReactiveExtensionClientImpl(
                storeClient, converter, schemeManager, Unstructured.OBJECT_MAPPER, indexEngine, txManager, registry);
        return new Harness(client, registry, converter, storeClient, repository, dbClient);
    }

    private static void registerLegacyUserIndexes(SchemeManager schemeManager) {
        var jsonMapper = JacksonUtils.MAPPER;
        schemeManager.register(User.class, indexSpecs -> {
            indexSpecs.add(IndexSpecs.<User, String>single("spec.displayName", String.class)
                    .indexFunc(user -> user.getSpec().getDisplayName()));
            indexSpecs.add(IndexSpecs.<User, Boolean>single("spec.emailVerified", Boolean.class)
                    .indexFunc(user -> user.getSpec().isEmailVerified()));
            indexSpecs.add(IndexSpecs.<User, String>single("spec.email", String.class)
                    .indexFunc(user -> Optional.ofNullable(user.getSpec().getEmail())
                            .map(String::toLowerCase)
                            .orElse(null)));
            indexSpecs.add(IndexSpecs.<User, String>multi(User.USER_RELATED_ROLES_INDEX, String.class)
                    .indexFunc(user -> Optional.ofNullable(user.getMetadata())
                            .map(MetadataOperator::getAnnotations)
                            .map(annotations -> annotations.get(User.ROLE_NAMES_ANNO))
                            .filter(org.springframework.util.StringUtils::hasText)
                            .map(rolesJson -> jsonMapper.readValue(rolesJson, new TypeReference<Set<String>>() {}))
                            .orElseGet(Set::of)));
            indexSpecs.add(IndexSpecs.<User, Boolean>single("spec.disabled", Boolean.class)
                    .indexFunc(user ->
                            java.util.Objects.requireNonNullElse(user.getSpec().getDisabled(), Boolean.FALSE))
                    .nullable(false));
        });
    }

    private static void registerLegacyRoleBindingIndexes(SchemeManager schemeManager) {
        schemeManager.register(RoleBinding.class, indexSpecs -> {
            indexSpecs.add(IndexSpecs.<RoleBinding, String>single("roleRef.name", String.class)
                    .indexFunc(roleBinding -> roleBinding.getRoleRef().getName()));
            indexSpecs.add(IndexSpecs.<RoleBinding, String>multi("subjects", String.class)
                    .indexFunc(roleBinding -> roleBinding.getSubjects().stream()
                            .map(RoleBinding.Subject::toString)
                            .collect(java.util.stream.Collectors.toSet())));
        });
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

    private record Harness(
            ReactiveExtensionClient client,
            ExtensionStorageRegistry registry,
            ExtensionConverter converter,
            ReactiveExtensionStoreClientImpl storeClient,
            ExtensionStoreRepository repository,
            DatabaseClient dbClient) {}
}
