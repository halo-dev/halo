package run.halo.app.extension.gc;

import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import run.halo.app.extension.ExtensionClient;
import run.halo.app.extension.FakeExtension;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.Scheme;
import run.halo.app.extension.SchemeManager;
import run.halo.app.extension.storage.ExtensionRecordStore;

@ExtendWith(MockitoExtension.class)
class GcReconcilerTest {

    @Mock
    ExtensionClient client;

    @Mock
    SchemeManager schemeManager;

    @Mock
    ExtensionRecordStore recordStore;

    @InjectMocks
    GcReconciler reconciler;

    @BeforeEach
    void setUp() {
        var scheme = Scheme.buildFromType(FakeExtension.class);
        when(schemeManager.get(scheme.groupVersionKind())).thenReturn(scheme);
    }

    @Test
    void shouldDoNothingIfExtensionNotFound() {
        var fake = createExtension();
        when(client.fetch(FakeExtension.class, fake.getMetadata().getName())).thenReturn(Optional.empty());

        var result = reconciler.reconcile(createGcRequest());
        assertNull(result);
        verify(recordStore, never()).hardDelete(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void shouldDoNothingIfFinalizersPresent() {
        var fake = createExtension();
        fake.getMetadata().setFinalizers(Set.of("fake-finalizer"));
        fake.getMetadata().setDeletionTimestamp(null);
        when(client.fetch(FakeExtension.class, fake.getMetadata().getName())).thenReturn(Optional.of(fake));

        var result = reconciler.reconcile(createGcRequest());
        assertNull(result);
        verify(recordStore, never()).hardDelete(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void shouldDoNothingIfDeletionTimestampIsNull() {
        var fake = createExtension();
        fake.getMetadata().setDeletionTimestamp(null);
        fake.getMetadata().setFinalizers(null);
        when(client.fetch(FakeExtension.class, fake.getMetadata().getName())).thenReturn(Optional.of(fake));

        var result = reconciler.reconcile(createGcRequest());
        assertNull(result);
        verify(recordStore, never()).hardDelete(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void shouldHardDeleteWhenDeletable() {
        var fake = createExtension();
        fake.getMetadata().setDeletionTimestamp(Instant.now());
        fake.getMetadata().setFinalizers(null);
        when(client.fetch(FakeExtension.class, fake.getMetadata().getName())).thenReturn(Optional.of(fake));
        when(recordStore.hardDelete(fake)).thenReturn(Mono.empty());

        var result = reconciler.reconcile(createGcRequest());
        assertNull(result);
        verify(recordStore).hardDelete(fake);
    }

    GcRequest createGcRequest() {
        var fake = createExtension();
        return new GcRequest(fake.groupVersionKind(), fake.getMetadata().getName());
    }

    FakeExtension createExtension() {
        var fake = new FakeExtension();
        var metadata = new Metadata();
        metadata.setName("fake");
        fake.setMetadata(metadata);
        return fake;
    }
}
