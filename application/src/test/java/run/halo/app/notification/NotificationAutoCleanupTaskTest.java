package run.halo.app.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import run.halo.app.infra.properties.HaloProperties;
import run.halo.app.notification.store.NotificationStore;

/**
 * Tests for {@link NotificationAutoCleanupTask}.
 *
 * @since 2.25.0
 */
@ExtendWith(MockitoExtension.class)
class NotificationAutoCleanupTaskTest {

    @Mock
    NotificationStore notificationStore;

    HaloProperties haloProperties;

    NotificationAutoCleanupTask task;

    @BeforeEach
    void setUp() {
        haloProperties = new HaloProperties();
        task = new NotificationAutoCleanupTask(notificationStore, haloProperties);
    }

    @Test
    void skipsWhenDisabled() {
        haloProperties.getNotification().setEnabled(false);

        task.cleanUp();

        verifyNoInteractions(notificationStore);
    }

    @Test
    void skipsWhenRetentionDaysNonPositive() {
        haloProperties.getNotification().setEnabled(true);
        haloProperties.getNotification().setRetentionDays(0);

        task.cleanUp();

        verifyNoInteractions(notificationStore);
    }

    @Test
    void deletesExpiredReadNotificationsInBatches() {
        haloProperties.getNotification().setEnabled(true);
        haloProperties.getNotification().setRetentionDays(30);
        when(notificationStore.deleteReadCreatedBefore(any(Instant.class), eq(NotificationAutoCleanupTask.BATCH_SIZE)))
                .thenReturn(Mono.just(42L));

        long deleted = task.cleanUpByRetentionDays();

        assertThat(deleted).isEqualTo(42L);
        verify(notificationStore)
                .deleteReadCreatedBefore(any(Instant.class), eq(NotificationAutoCleanupTask.BATCH_SIZE));
    }
}
