package run.halo.app.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import run.halo.app.extension.ListResult;
import run.halo.app.extension.PageRequestImpl;
import run.halo.app.infra.exception.AccessDeniedException;
import run.halo.app.infra.exception.NotFoundException;
import run.halo.app.notification.store.NotificationRecord;
import run.halo.app.notification.store.NotificationStore;

/**
 * Tests for {@link DefaultNotificationService}.
 *
 * @author guqing
 * @since 2.10.0
 */
@ExtendWith(MockitoExtension.class)
class DefaultNotificationServiceTest {

    @Mock
    NotificationStore notificationStore;

    @InjectMocks
    DefaultNotificationService notificationService;

    @Test
    void listByUserDelegatesToStore() {
        var pageRequest = PageRequestImpl.of(1, 20);
        var record = record("n1", "alice", true);
        var expected = new ListResult<>(1, 20, 1L, List.of(record));
        when(notificationStore.listByRecipient("alice", true, null, pageRequest))
                .thenReturn(Mono.just(expected));

        StepVerifier.create(notificationService.listByUser("alice", true, null, pageRequest))
                .expectNext(expected)
                .verifyComplete();
    }

    @Test
    void countUnreadByUserDelegatesToStore() {
        when(notificationStore.countUnreadByRecipient("alice")).thenReturn(Mono.just(5L));

        StepVerifier.create(notificationService.countUnreadByUser("alice"))
                .expectNext(5L)
                .verifyComplete();
    }

    @Test
    void getByNameChecksOwnership() {
        var record = record("n1", "alice", true);
        when(notificationStore.findByName("n1")).thenReturn(Mono.just(record));
        when(notificationStore.findByName("missing")).thenReturn(Mono.empty());

        StepVerifier.create(notificationService.getByName("alice", "n1"))
                .expectNext(record)
                .verifyComplete();

        StepVerifier.create(notificationService.getByName("bob", "n1"))
                .expectError(AccessDeniedException.class)
                .verify();

        StepVerifier.create(notificationService.getByName("alice", "missing"))
                .expectError(NotFoundException.class)
                .verify();
    }

    @Test
    void markAsReadUpdatesSingleRecordAndEnforcesOwnership() {
        var record = record("n1", "alice", true);
        when(notificationStore.findByName("n1")).thenReturn(Mono.just(record));
        when(notificationStore.findByName("missing")).thenReturn(Mono.empty());
        when(notificationStore.markAsRead(eq("alice"), eq("n1"), any(Instant.class)))
                .thenReturn(Mono.just(1L));

        StepVerifier.create(notificationService.markAsRead("alice", "missing"))
                .expectError(NotFoundException.class)
                .verify();

        StepVerifier.create(notificationService.markAsRead("bob", "n1"))
                .expectError(AccessDeniedException.class)
                .verify();

        StepVerifier.create(notificationService.markAsRead("alice", "n1"))
                .assertNext(updated -> {
                    assertThat(updated.isUnread()).isFalse();
                    assertThat(updated.getLastReadAt()).isNotNull();
                })
                .verifyComplete();
    }

    @Test
    void markAsReadIsIdempotentWhenAlreadyRead() {
        var originalReadAt = Instant.parse("2026-12-01T10:00:00Z");
        var record = record("n2", "alice", false);
        record.setLastReadAt(originalReadAt);
        when(notificationStore.findByName("n2")).thenReturn(Mono.just(record));

        StepVerifier.create(notificationService.markAsRead("alice", "n2"))
                .assertNext(result -> {
                    assertThat(result.isUnread()).isFalse();
                    assertThat(result.getLastReadAt()).isEqualTo(originalReadAt);
                })
                .verifyComplete();
        verify(notificationStore, never()).markAsRead(any(), any(), any());
    }

    @Test
    void shouldGetUnreadAndReadNotificationStats() {
        when(notificationStore.countByRecipient("alice", true)).thenReturn(Mono.just(3L));
        when(notificationStore.countByRecipient("alice", false)).thenReturn(Mono.just(7L));

        StepVerifier.create(notificationService.getStatsByUser("alice"))
                .expectNext(new UserNotificationStats(3, 7))
                .verifyComplete();
    }

    @Test
    void markAllAndSpecifiedAsReadUseBulkStoreOperations() {
        when(notificationStore.markAllAsRead(eq("alice"), any(Instant.class))).thenReturn(Mono.just(10L));
        when(notificationStore.markSpecifiedAsRead(eq("alice"), eq(List.of("n1", "n2")), any(Instant.class)))
                .thenReturn(Mono.just(2L));

        StepVerifier.create(notificationService.markAllAsRead("alice"))
                .expectNext(10L)
                .verifyComplete();

        StepVerifier.create(notificationService.markSpecifiedAsRead("alice", List.of("n1", "n2")))
                .expectNext(2L)
                .verifyComplete();
    }

    @Test
    void deleteByNameChecksOwnershipAndDeletes() {
        var record = record("n1", "alice", false);
        when(notificationStore.findByName("n1")).thenReturn(Mono.just(record));
        when(notificationStore.deleteByNameAndRecipient("alice", "n1")).thenReturn(Mono.just(1L));

        StepVerifier.create(notificationService.deleteByName("bob", "n1"))
                .expectError(AccessDeniedException.class)
                .verify();

        StepVerifier.create(notificationService.deleteByName("alice", "n1"))
                .expectNext(record)
                .verifyComplete();
        verify(notificationStore).deleteByNameAndRecipient("alice", "n1");
    }

    @Test
    void deleteAllByUserDelegatesToStore() {
        when(notificationStore.deleteAllByRecipient("alice", false)).thenReturn(Mono.just(4L));

        StepVerifier.create(notificationService.deleteAllByUser("alice", false))
                .expectNext(4L)
                .verifyComplete();
    }

    private static NotificationRecord record(String name, String recipient, boolean unread) {
        return NotificationRecord.builder()
                .name(name)
                .recipient(recipient)
                .reasonType("new-comment-on-post")
                .title("Title")
                .rawContent("Raw")
                .htmlContent("<p>Html</p>")
                .unread(unread)
                .createdAt(Instant.now())
                .build();
    }
}
