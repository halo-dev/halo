package run.halo.app.notification;

import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import org.springframework.util.Assert;
import reactor.core.publisher.Mono;
import run.halo.app.extension.ListResult;
import run.halo.app.extension.PageRequest;
import run.halo.app.infra.exception.AccessDeniedException;
import run.halo.app.infra.exception.NotFoundException;
import run.halo.app.notification.store.NotificationRecord;
import run.halo.app.notification.store.NotificationStore;

/**
 * Default implementation of {@link UserNotificationService} backed by {@link NotificationStore}.
 *
 * @author guqing
 * @since 2.10.0
 */
@Component
@RequiredArgsConstructor
public class DefaultNotificationService implements UserNotificationService {

    private final NotificationStore notificationStore;

    @Override
    public Mono<ListResult<NotificationRecord>> listByUser(
            String username, @Nullable Boolean unread, @Nullable String reasonType, PageRequest pageRequest) {
        return notificationStore.listByRecipient(username, unread, reasonType, pageRequest);
    }

    @Override
    public Mono<UserNotificationStats> getStatsByUser(String username) {
        return Mono.zip(
                        notificationStore.countByRecipient(username, true),
                        notificationStore.countByRecipient(username, false))
                .map(tuple -> new UserNotificationStats(tuple.getT1(), tuple.getT2()));
    }

    @Override
    public Mono<Long> countUnreadByUser(String username) {
        return notificationStore.countUnreadByRecipient(username);
    }

    @Override
    public Mono<NotificationRecord> getByName(String username, String name) {
        return notificationStore
                .findByName(name)
                .switchIfEmpty(Mono.error(() -> new NotFoundException("Notification [" + name + "] was not found.")))
                .doOnNext(record -> {
                    if (!isRecipient(record, username)) {
                        throw new AccessDeniedException("You have no permission to access this notification.");
                    }
                });
    }

    @Override
    public Mono<NotificationRecord> markAsRead(String username, String name) {
        return notificationStore
                .findByName(name)
                .switchIfEmpty(Mono.error(() -> new NotFoundException("Notification [" + name + "] was not found.")))
                .doOnNext(record -> {
                    if (!isRecipient(record, username)) {
                        throw new AccessDeniedException("You have no permission to access this notification.");
                    }
                })
                .flatMap(record -> {
                    if (!record.isUnread()) {
                        return Mono.just(record);
                    }
                    var now = Instant.now();
                    return notificationStore.markAsRead(username, name, now).map(updated -> {
                        record.setUnread(false);
                        record.setLastReadAt(now);
                        return record;
                    });
                });
    }

    @Override
    public Mono<Long> markAllAsRead(String username) {
        return notificationStore.markAllAsRead(username, Instant.now());
    }

    @Override
    public Mono<Long> markSpecifiedAsRead(String username, List<String> names) {
        return notificationStore.markSpecifiedAsRead(username, names, Instant.now());
    }

    @Override
    public Mono<NotificationRecord> deleteByName(String username, String name) {
        return notificationStore
                .findByName(name)
                .switchIfEmpty(Mono.error(() -> new NotFoundException("Notification [" + name + "] was not found.")))
                .doOnNext(record -> {
                    if (!isRecipient(record, username)) {
                        throw new AccessDeniedException("You have no permission to delete this notification.");
                    }
                })
                .flatMap(record -> notificationStore
                        .deleteByNameAndRecipient(username, name)
                        .thenReturn(record));
    }

    @Override
    public Mono<Long> deleteAllByUser(String username, @Nullable Boolean unread) {
        return notificationStore.deleteAllByRecipient(username, unread);
    }

    static boolean isRecipient(NotificationRecord record, String username) {
        Assert.notNull(record, "Notification record must not be null");
        Assert.notNull(username, "Username must not be null");
        return username.equals(record.getRecipient());
    }
}
