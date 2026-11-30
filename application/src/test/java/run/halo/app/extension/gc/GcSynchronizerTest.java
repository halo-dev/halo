package run.halo.app.extension.gc;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import run.halo.app.extension.ExtensionClient;
import run.halo.app.extension.FakeExtension;
import run.halo.app.extension.ListOptions;
import run.halo.app.extension.Scheme;
import run.halo.app.extension.SchemeManager;
import run.halo.app.extension.controller.RequestQueue;

@ExtendWith(MockitoExtension.class)
class GcSynchronizerTest {

    @Mock
    ExtensionClient client;

    @Mock
    SchemeManager schemeManager;

    @Mock
    RequestQueue<GcRequest> queue;

    @InjectMocks
    GcSynchronizer synchronizer;

    @Test
    void shouldStartNormally() {
        synchronizer.start();

        assertFalse(synchronizer.isDisposed());
        verify(client).watch(isA(GcWatcher.class));
        verify(schemeManager).schemes();
    }

    @Test
    void shouldDisposeSuccessfully() {
        assertFalse(synchronizer.isDisposed());

        synchronizer.dispose();

        assertTrue(synchronizer.isDisposed());
    }

    @Test
    void shouldListDeletedNamesInBatches() {
        var scheme = Scheme.buildFromType(FakeExtension.class);
        when(schemeManager.schemes()).thenReturn(List.of(scheme));
        var firstBatch = IntStream.range(0, 1000).mapToObj(i -> "fake-" + i).toList();
        var secondBatch = List.of("fake-1000");
        when(client.listTopNames(eq(FakeExtension.class), any(ListOptions.class), any(Sort.class), eq(1000)))
                .thenReturn(firstBatch, secondBatch);

        synchronizer.start();

        var requestCaptor = ArgumentCaptor.forClass(GcRequest.class);
        verify(queue, times(1001)).addImmediately(requestCaptor.capture());
        assertThat(requestCaptor.getAllValues())
                .extracting(GcRequest::name)
                .containsAll(firstBatch)
                .containsAll(secondBatch);
        verify(client, never()).listAll(any(), any(), any());
    }

    @Test
    void shouldNotEnqueueWhenNoDeletedNames() {
        var scheme = Scheme.buildFromType(FakeExtension.class);
        when(schemeManager.schemes()).thenReturn(List.of(scheme));
        when(client.listTopNames(eq(FakeExtension.class), any(ListOptions.class), any(Sort.class), eq(1000)))
                .thenReturn(List.of());

        synchronizer.start();

        verify(queue, never()).addImmediately(any());
        verify(client, never()).listAll(any(), any(), any());
    }
}
