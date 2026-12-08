package run.halo.app.notification;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import run.halo.app.infra.properties.HaloProperties;
import run.halo.app.infra.utils.ReactiveUtils;
import run.halo.app.notification.store.NotificationStore;

/**
 * Periodically cleans up old read notification records from the {@code notifications} table.
 *
 * <p>Read notifications older than the configured retention period are deleted in bounded SQL batches.
 *
 * <p>The cleanup is skipped entirely when {@link NotificationProperties#isEnabled()} is {@code false} or the retention
 * period is not positive.
 *
 * @author programmerloverun
 * @since 2.25.0
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationAutoCleanupTask {

    static final Duration BLOCKING_TIMEOUT = ReactiveUtils.DEFAULT_TIMEOUT;
    static final int BATCH_SIZE = 1000;

    private final NotificationStore notificationStore;
    private final HaloProperties haloProperties;

    /**
     * Triggered by the cron expression configured via {@code halo.notification.auto-cleanup.cleanup-cron} (defaults to
     * 3:00 AM daily).
     */
    @Scheduled(cron = "${halo.notification.auto-cleanup.cleanup-cron:0 0 3 * * ?}")
    public void cleanUp() {
        var properties = haloProperties.getNotification();
        if (!properties.isEnabled()) {
            log.debug("Notification auto-cleanup is disabled, skipping.");
            return;
        }
        if (!properties.isRetentionByDaysEnabled()) {
            log.info(
                    "Notification retention by days is disabled because retention-days is {}, skipping.",
                    properties.getRetentionDays());
            return;
        }
        log.info("Starting notification auto-cleanup job...");

        long deleted = cleanUpByRetentionDays();
        log.info("Deleted {} notification(s) older than {} day(s).", deleted, properties.getRetentionDays());

        log.info("Notification auto-cleanup finished. Total deleted: {}.", deleted);
    }

    long cleanUpByRetentionDays() {
        Long deleted = notificationStore
                .deleteReadCreatedBefore(getRetentionThreshold(), BATCH_SIZE)
                .block(BLOCKING_TIMEOUT);
        return deleted != null ? deleted : 0L;
    }

    /** Returns the cut-off instant: notifications created before this point are expired. */
    Instant getRetentionThreshold() {
        return Instant.now().minus(haloProperties.getNotification().getRetentionDays(), ChronoUnit.DAYS);
    }
}
