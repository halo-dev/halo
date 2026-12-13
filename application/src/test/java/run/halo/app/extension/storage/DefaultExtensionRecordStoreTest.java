package run.halo.app.extension.storage;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.transaction.ReactiveTransaction;
import org.springframework.transaction.ReactiveTransactionManager;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import run.halo.app.extension.ExtensionConverter;
import run.halo.app.extension.FakeExtension;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.Unstructured;
import run.halo.app.extension.index.IndexEngine;
import run.halo.app.extension.store.ExtensionStore;
import run.halo.app.extension.store.ExtensionStoreRepository;
import run.halo.app.extension.store.ReactiveExtensionStoreClient;

class DefaultExtensionRecordStoreTest {

    @Test
    void shouldDeleteLegacyRowAndIndexWhenTypeHasNoRelationalStorage() {
        var repository = mock(ExtensionStoreRepository.class);
        var entityTemplate = mock(R2dbcEntityTemplate.class);
        var storeClient = mock(ReactiveExtensionStoreClient.class);
        var converter = mock(ExtensionConverter.class);
        var indexEngine = mock(IndexEngine.class);
        var txManager = mock(ReactiveTransactionManager.class);
        var registry = ExtensionStorageRegistry.empty();
        var recordStore = new DefaultExtensionRecordStore(
                repository, entityTemplate, storeClient, converter, indexEngine, txManager, registry);

        var fake = new FakeExtension();
        var metadata = new Metadata();
        metadata.setName("fake");
        metadata.setVersion(1L);
        fake.setMetadata(metadata);

        var store = new ExtensionStore();
        store.setName("fake-store-name");
        store.setVersion(1L);
        when(converter.convertTo(fake)).thenReturn(store);
        doNothing().when(indexEngine).delete(any());
        var tx = mock(ReactiveTransaction.class);
        when(txManager.getReactiveTransaction(any())).thenReturn(Mono.just(tx));
        when(txManager.commit(tx)).thenReturn(Mono.empty());
        when(storeClient.delete("fake-store-name", 1L)).thenReturn(Mono.just(store));

        StepVerifier.create(recordStore.hardDelete(fake)).verifyComplete();

        verify(storeClient).delete("fake-store-name", 1L);
        verify(indexEngine).delete(List.of(fake));
        verifyNoInteractions(repository);
    }

    @Test
    void shouldHardDeleteViaRelationalStorageWithoutTouchingLegacyStoreOrIndex() {
        var repository = mock(ExtensionStoreRepository.class);
        var entityTemplate = mock(R2dbcEntityTemplate.class);
        var storeClient = mock(ReactiveExtensionStoreClient.class);
        var converter = mock(ExtensionConverter.class);
        var indexEngine = mock(IndexEngine.class);
        var txManager = mock(ReactiveTransactionManager.class);
        @SuppressWarnings("unchecked")
        ExtensionStorage<FakeExtension> relationalStorage = mock(ExtensionStorage.class);
        when(relationalStorage.extensionType()).thenReturn(FakeExtension.class);
        when(relationalStorage.usesInMemoryIndex()).thenReturn(false);
        when(relationalStorage.hardDelete("fake", 3L)).thenReturn(Mono.empty());
        var registry = new ExtensionStorageRegistry(List.of(relationalStorage));
        var recordStore = new DefaultExtensionRecordStore(
                repository, entityTemplate, storeClient, converter, indexEngine, txManager, registry);

        var fake = new FakeExtension();
        var metadata = new Metadata();
        metadata.setName("fake");
        metadata.setVersion(3L);
        fake.setMetadata(metadata);

        StepVerifier.create(recordStore.hardDelete(fake)).verifyComplete();

        verify(relationalStorage).hardDelete("fake", 3L);
        verify(storeClient, never()).delete(any(), any());
        verifyNoInteractions(converter, indexEngine, repository);
    }

    @Test
    void shouldHardDeleteUnstructuredViaRelationalStorageByGvk() {
        var repository = mock(ExtensionStoreRepository.class);
        var entityTemplate = mock(R2dbcEntityTemplate.class);
        var storeClient = mock(ReactiveExtensionStoreClient.class);
        var converter = mock(ExtensionConverter.class);
        var indexEngine = mock(IndexEngine.class);
        var txManager = mock(ReactiveTransactionManager.class);
        @SuppressWarnings("unchecked")
        ExtensionStorage<FakeExtension> relationalStorage = mock(ExtensionStorage.class);
        when(relationalStorage.extensionType()).thenReturn(FakeExtension.class);
        when(relationalStorage.usesInMemoryIndex()).thenReturn(false);
        when(relationalStorage.hardDelete("fake", 4L)).thenReturn(Mono.empty());
        var registry = new ExtensionStorageRegistry(List.of(relationalStorage));
        var recordStore = new DefaultExtensionRecordStore(
                repository, entityTemplate, storeClient, converter, indexEngine, txManager, registry);

        var fake = new FakeExtension();
        var metadata = new Metadata();
        metadata.setName("fake");
        metadata.setVersion(4L);
        fake.setMetadata(metadata);
        var unstructured = Unstructured.OBJECT_MAPPER.convertValue(fake, Unstructured.class);

        StepVerifier.create(recordStore.hardDelete(unstructured)).verifyComplete();

        verify(relationalStorage).hardDelete("fake", 4L);
        verify(storeClient, never()).delete(any(), any());
        verifyNoInteractions(converter, indexEngine, repository);
    }
}
