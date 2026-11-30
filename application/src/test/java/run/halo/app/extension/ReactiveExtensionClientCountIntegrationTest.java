package run.halo.app.extension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import io.r2dbc.spi.ConnectionFactories;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.data.r2dbc.repository.support.R2dbcRepositoryFactory;
import org.springframework.r2dbc.connection.R2dbcTransactionManager;
import run.halo.app.extension.index.IndexEngineTestSupport;
import run.halo.app.extension.index.IndexSnapshotManager;
import run.halo.app.extension.index.IndexSnapshotWriteBarrier;
import run.halo.app.extension.index.IndexSpecs;
import run.halo.app.extension.index.query.Queries;
import run.halo.app.extension.router.selector.FieldSelector;
import run.halo.app.extension.router.selector.LabelSelector;
import run.halo.app.extension.store.ExtensionStoreRepository;
import run.halo.app.extension.store.ReactiveExtensionStoreClientImpl;

class ReactiveExtensionClientCountIntegrationTest {

    @Test
    void listByTotalShouldMatchCountByWithLabelAndFieldSelectors() {
        var factory = ConnectionFactories.get("r2dbc:h2:mem:///count-" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1");
        var template = new R2dbcEntityTemplate(factory);
        template.getDatabaseClient()
                .sql("CREATE TABLE \"extensions\" (name VARCHAR(255) PRIMARY KEY, data BLOB, version BIGINT)")
                .then()
                .block();
        var repository = new R2dbcRepositoryFactory(template).getRepository(ExtensionStoreRepository.class);
        var store = new ReactiveExtensionStoreClientImpl(repository, template, new IndexSnapshotWriteBarrier());
        var engine = IndexEngineTestSupport.newIndexEngine();
        @SuppressWarnings("unchecked")
        var snapshots = (ObjectProvider<IndexSnapshotManager>) mock(ObjectProvider.class);
        var schemes = new DefaultSchemeManager(engine, event -> {}, snapshots);
        schemes.register(
                FakeExtension.class,
                specs -> specs.add(IndexSpecs.<FakeExtension, String>single("status.state", String.class)
                        .indexFunc(fake -> fake.getStatus().getState())
                        .build()));
        var client = new ReactiveExtensionClientImpl(
                store,
                new JSONExtensionConverter(schemes),
                schemes,
                Unstructured.OBJECT_MAPPER,
                engine,
                new R2dbcTransactionManager(factory));
        try {
            create(client, "first", "active", "match");
            create(client, "second", "inactive", "match");
            create(client, "third", "active", "other");

            var options = new ListOptions();
            options.setLabelSelector(
                    LabelSelector.builder().eq("group", "match").build());
            options.setFieldSelector(FieldSelector.of(Queries.equal("status.state", "active")));

            var total = client.listBy(FakeExtension.class, options, PageRequestImpl.ofSize(1))
                    .block()
                    .getTotal();
            var count = client.countBy(FakeExtension.class, options).block();

            assertThat(total).isEqualTo(1L);
            assertThat(count).isEqualTo(total);
        } finally {
            client.destroy();
        }
    }

    private static void create(ReactiveExtensionClient client, String name, String state, String group) {
        var fake = FakeExtension.createFake(name);
        fake.getMetadata().setLabels(Map.of("group", group));
        fake.getStatus().setState(state);
        client.create(fake).block();
    }
}
