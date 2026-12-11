package run.halo.app.notification.store;

import static org.assertj.core.api.Assertions.assertThat;

import io.r2dbc.spi.ConnectionFactories;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.domain.Sort;
import org.springframework.data.r2dbc.convert.MappingR2dbcConverter;
import org.springframework.data.r2dbc.core.DefaultReactiveDataAccessStrategy;
import org.springframework.data.r2dbc.core.R2dbcEntityTemplate;
import org.springframework.data.r2dbc.dialect.DialectResolver;
import org.springframework.data.r2dbc.mapping.R2dbcMappingContext;
import org.springframework.r2dbc.core.DatabaseClient;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;
import run.halo.app.extension.PageRequestImpl;
import run.halo.app.notification.UserIdentity;

/**
 * Integration tests for {@link R2dbcNotificationStore} and {@link R2dbcNotificationUnsubscriptionStore} against H2
 * initialized with {@code schema-h2.sql}.
 */
class R2dbcNotificationStoreIntegrationTest {

    R2dbcNotificationStore notificationStore;
    R2dbcNotificationUnsubscriptionStore unsubscriptionStore;

    @BeforeEach
    void setUp() throws Exception {
        var factory = ConnectionFactories.get(
                "r2dbc:h2:mem:///notif-" + UUID.randomUUID() + "?options=MODE=MySQL;DB_CLOSE_DELAY=-1");
        var databaseClient = DatabaseClient.create(factory);
        var schemaSql = new ClassPathResource("schema-h2.sql").getContentAsString(StandardCharsets.UTF_8);
        for (String statement : schemaSql.split(";")) {
            var trimmed = statement.trim();
            if (!trimmed.isEmpty()) {
                databaseClient.sql(trimmed).fetch().rowsUpdated().block();
            }
        }
        var mappingContext = new R2dbcMappingContext();
        mappingContext.setForceQuote(false);
        var converter = new MappingR2dbcConverter(mappingContext);
        var strategy = new DefaultReactiveDataAccessStrategy(DialectResolver.getDialect(factory), converter);
        var template = new R2dbcEntityTemplate(databaseClient, strategy);
        notificationStore = new R2dbcNotificationStore(template);
        unsubscriptionStore = new R2dbcNotificationUnsubscriptionStore(template);
    }

    @Test
    void shouldInsertQueryFilterPaginateAndBulkUpdateNotifications() {
        var now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        var n1 = record("n1", "alice", "new-comment-on-post", true, now.minusSeconds(30));
        var n2 = record("n2", "alice", "someone-replied-to-you", true, now.minusSeconds(20));
        var n3 = record("n3", "alice", "new-comment-on-post", false, now.minusSeconds(10));
        var n4 = record("n4", "bob", "new-comment-on-post", true, now);

        Flux.just(n1, n2, n3, n4)
                .concatMap(notificationStore::insert)
                .then()
                .as(StepVerifier::create)
                .verifyComplete();

        // Count unread for alice
        StepVerifier.create(notificationStore.countUnreadByRecipient("alice"))
                .expectNext(2L)
                .verifyComplete();

        // List unread for alice sorted by createdAt DESC
        StepVerifier.create(notificationStore.listByRecipient(
                        "alice", true, null, PageRequestImpl.of(1, 1, Sort.by(Sort.Order.desc("createdAt")))))
                .assertNext(page -> {
                    assertThat(page.getTotal()).isEqualTo(2L);
                    assertThat(page.getItems()).hasSize(1);
                    assertThat(page.getItems().getFirst().getName()).isEqualTo("n2");
                })
                .verifyComplete();

        // Filter by reasonType
        StepVerifier.create(notificationStore.listByRecipient(
                        "alice", null, "new-comment-on-post", PageRequestImpl.of(1, 10)))
                .assertNext(page -> {
                    assertThat(page.getTotal()).isEqualTo(2L);
                    assertThat(page.getItems())
                            .extracting(NotificationRecord::getName)
                            .containsExactly("n3", "n1");
                })
                .verifyComplete();

        // Mark specified as read (does not touch bob's n4)
        StepVerifier.create(notificationStore.markSpecifiedAsRead("alice", List.of("n1", "n4"), now))
                .expectNext(1L)
                .verifyComplete();

        StepVerifier.create(notificationStore.countUnreadByRecipient("alice"))
                .expectNext(1L)
                .verifyComplete();

        // Mark all as read for alice
        StepVerifier.create(notificationStore.markAllAsRead("alice", now))
                .expectNext(1L)
                .verifyComplete();

        StepVerifier.create(notificationStore.countUnreadByRecipient("alice"))
                .expectNext(0L)
                .verifyComplete();
        StepVerifier.create(notificationStore.countUnreadByRecipient("bob"))
                .expectNext(1L)
                .verifyComplete();

        // Delete all read for alice
        StepVerifier.create(notificationStore.deleteAllByRecipient("alice", false))
                .expectNext(3L)
                .verifyComplete();

        StepVerifier.create(notificationStore.findByName("n4"))
                .assertNext(found -> assertThat(found.getRecipient()).isEqualTo("bob"))
                .verifyComplete();
    }

    @Test
    void shouldDeleteExpiredReadNotificationsInBatchesOnly() {
        var now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        var threshold = now.minus(30, ChronoUnit.DAYS);

        Flux.just(
                        record("old-read-1", "alice", "rt", false, threshold.minusSeconds(100)),
                        record("old-read-2", "alice", "rt", false, threshold.minusSeconds(50)),
                        record("old-read-3", "alice", "rt", false, threshold.minusSeconds(10)),
                        record("old-unread", "alice", "rt", true, threshold.minusSeconds(200)),
                        record("recent-read", "alice", "rt", false, threshold.plusSeconds(100)))
                .concatMap(notificationStore::insert)
                .then()
                .as(StepVerifier::create)
                .verifyComplete();

        StepVerifier.create(notificationStore.deleteReadCreatedBefore(threshold, 2))
                .expectNext(3L)
                .verifyComplete();

        StepVerifier.create(notificationStore.findByName("old-unread"))
                .expectNextCount(1)
                .verifyComplete();
        StepVerifier.create(notificationStore.findByName("recent-read"))
                .expectNextCount(1)
                .verifyComplete();
        StepVerifier.create(notificationStore.findByName("old-read-1")).verifyComplete();
    }

    @Test
    void shouldPersistAndCheckAnonymousUnsubscriptionsCaseInsensitivelyAndIdempotently() {
        var upper = UserIdentity.anonymousWithEmail("Guest@Example.COM").name();
        var lower = UserIdentity.anonymousWithEmail("guest@example.com").name();

        StepVerifier.create(unsubscriptionStore.isUnsubscribed(lower, "someone-replied-to-you"))
                .expectNext(false)
                .verifyComplete();

        StepVerifier.create(unsubscriptionStore.unsubscribe(upper, "someone-replied-to-you"))
                .verifyComplete();
        // Idempotent second call
        StepVerifier.create(unsubscriptionStore.unsubscribe(lower, "someone-replied-to-you"))
                .verifyComplete();

        StepVerifier.create(unsubscriptionStore.isUnsubscribed(lower, "someone-replied-to-you"))
                .expectNext(true)
                .verifyComplete();
        StepVerifier.create(unsubscriptionStore.isUnsubscribed(lower, "other-reason"))
                .expectNext(false)
                .verifyComplete();

        StepVerifier.create(unsubscriptionStore.resubscribe(upper, "someone-replied-to-you"))
                .verifyComplete();
        StepVerifier.create(unsubscriptionStore.isUnsubscribed(lower, "someone-replied-to-you"))
                .expectNext(false)
                .verifyComplete();
    }

    @Test
    void shouldAbbreviateOversizedTitleAndPreserveLastReadAtOnRepeatedMarkAsRead() {
        var now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        var longTitle = "A".repeat(700);
        var rec = NotificationRecord.builder()
                .name("long-title-1")
                .recipient("alice")
                .reasonType("rt")
                .title(longTitle)
                .unread(true)
                .createdAt(now)
                .build();

        StepVerifier.create(notificationStore.insert(rec))
                .assertNext(saved -> {
                    assertThat(saved.getTitle().length()).isLessThanOrEqualTo(R2dbcNotificationStore.MAX_TITLE_LENGTH);
                    assertThat(saved.getTitle()).endsWith("...");
                })
                .verifyComplete();

        var firstReadAt = now.plusSeconds(10);
        var secondReadAt = now.plusSeconds(60);
        StepVerifier.create(notificationStore.markAsRead("alice", "long-title-1", firstReadAt))
                .expectNext(1L)
                .verifyComplete();
        StepVerifier.create(notificationStore.markAsRead("alice", "long-title-1", secondReadAt))
                .expectNext(0L)
                .verifyComplete();
        StepVerifier.create(notificationStore.findByName("long-title-1"))
                .assertNext(found -> assertThat(found.getLastReadAt()).isEqualTo(firstReadAt))
                .verifyComplete();
    }

    private static NotificationRecord record(
            String name, String recipient, String reasonType, boolean unread, Instant createdAt) {
        return NotificationRecord.builder()
                .name(name)
                .recipient(recipient)
                .reasonType(reasonType)
                .title("Title " + name)
                .rawContent("Raw " + name)
                .htmlContent("<p>" + name + "</p>")
                .unread(unread)
                .createdAt(createdAt)
                .build();
    }
}
