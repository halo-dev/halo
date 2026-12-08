package run.halo.app.notification.store;

import java.time.Instant;
import java.util.Collection;
import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;
import run.halo.app.extension.ListResult;
import run.halo.app.extension.PageRequest;

/**
 * Persistence store for on-site {@link NotificationRecord} rows.
 *
 * @since 2.28.0
 */
public interface NotificationStore {

    Mono<NotificationRecord> insert(NotificationRecord record);

    Mono<NotificationRecord> findByName(String name);

    Mono<NotificationRecord> findByNameAndRecipient(String name, String recipient);

    Mono<ListResult<NotificationRecord>> listByRecipient(
            String recipient, @Nullable Boolean unread, @Nullable String reasonType, PageRequest pageRequest);

    Mono<Long> countByRecipient(String recipient, boolean unread);

    default Mono<Long> countUnreadByRecipient(String recipient) {
        return countByRecipient(recipient, true);
    }

    Mono<Long> markAsRead(String recipient, String name, Instant readAt);

    Mono<Long> markSpecifiedAsRead(String recipient, Collection<String> names, Instant readAt);

    Mono<Long> markAllAsRead(String recipient, Instant readAt);

    Mono<Long> deleteByNameAndRecipient(String recipient, String name);

    Mono<Long> deleteAllByRecipient(String recipient, @Nullable Boolean unread);

    /**
     * Deletes read notifications created before {@code threshold} in bounded batches.
     *
     * @param threshold exclusive upper bound on {@code created_at}
     * @param batchSize maximum number of rows deleted per batch
     * @return total number of deleted rows
     */
    Mono<Long> deleteReadCreatedBefore(Instant threshold, int batchSize);
}
