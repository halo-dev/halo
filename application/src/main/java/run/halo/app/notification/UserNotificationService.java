package run.halo.app.notification;

import java.util.List;
import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Mono;
import run.halo.app.extension.ListResult;
import run.halo.app.extension.PageRequest;
import run.halo.app.notification.store.NotificationRecord;

/**
 * Service for querying and managing a user's on-site notifications.
 *
 * @author guqing
 * @since 2.10.0
 */
public interface UserNotificationService {

    /** Lists notifications for the given user. */
    Mono<ListResult<NotificationRecord>> listByUser(
            String username, @Nullable Boolean unread, @Nullable String reasonType, PageRequest pageRequest);

    /**
     * Gets unread and read notification counts for the given user.
     *
     * @param username user metadata.name
     * @return unread and read notification counts
     */
    Mono<UserNotificationStats> getStatsByUser(String username);

    /**
     * Counts unread notifications for the given user.
     *
     * @since 2.28.0
     */
    Mono<Long> countUnreadByUser(String username);

    /** Gets a single notification if it belongs to the given user. */
    Mono<NotificationRecord> getByName(String username, String name);

    /** Marks a single notification as read if it belongs to the given user. */
    Mono<NotificationRecord> markAsRead(String username, String name);

    /**
     * Marks all unread notifications of the user as read in one bulk operation.
     *
     * @return number of notifications updated
     */
    Mono<Long> markAllAsRead(String username);

    /**
     * Marks the specified unread notifications of the user as read in one bulk operation.
     *
     * @return number of notifications updated
     */
    Mono<Long> markSpecifiedAsRead(String username, List<String> names);

    /** Deletes a single notification if it belongs to the given user. */
    Mono<NotificationRecord> deleteByName(String username, String name);

    /**
     * Deletes notifications of the user matching the optional unread filter.
     *
     * @return number of notifications deleted
     */
    Mono<Long> deleteAllByUser(String username, @Nullable Boolean unread);
}
