package run.halo.app.notification.store;

import static org.springframework.data.relational.core.query.Criteria.where;

import java.time.Instant;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.r2dbc.core.R2dbcEntityOperations;
import org.springframework.data.relational.core.query.Query;
import org.springframework.stereotype.Repository;
import org.springframework.util.Assert;
import reactor.core.publisher.Mono;
import run.halo.app.notification.UserIdentity;

/**
 * R2DBC implementation of {@link NotificationUnsubscriptionStore}.
 *
 * @since 2.28.0
 */
@Repository
@RequiredArgsConstructor
public class R2dbcNotificationUnsubscriptionStore implements NotificationUnsubscriptionStore {

    private final R2dbcEntityOperations entityOperations;

    @Override
    public Mono<Boolean> isUnsubscribed(String recipient, String reasonType) {
        Assert.hasText(recipient, "Recipient must not be blank");
        Assert.hasText(reasonType, "ReasonType must not be blank");
        var normalized = normalizeRecipient(recipient);
        var query =
                Query.query(where("recipient").is(normalized).and("reason_type").is(reasonType));
        return entityOperations.exists(query, NotificationUnsubscription.class);
    }

    @Override
    public Mono<Void> unsubscribe(String recipient, String reasonType) {
        Assert.hasText(recipient, "Recipient must not be blank");
        Assert.hasText(reasonType, "ReasonType must not be blank");
        var normalized = normalizeRecipient(recipient);
        return isUnsubscribed(normalized, reasonType)
                .filter(Boolean.FALSE::equals)
                .flatMap(ignored -> entityOperations
                        .insert(new NotificationUnsubscription(normalized, reasonType, Instant.now()))
                        .onErrorResume(DataIntegrityViolationException.class, ex -> Mono.empty()))
                .then();
    }

    @Override
    public Mono<Void> resubscribe(String recipient, String reasonType) {
        Assert.hasText(recipient, "Recipient must not be blank");
        Assert.hasText(reasonType, "ReasonType must not be blank");
        var normalized = normalizeRecipient(recipient);
        var query =
                Query.query(where("recipient").is(normalized).and("reason_type").is(reasonType));
        return entityOperations.delete(query, NotificationUnsubscription.class).then();
    }

    static String normalizeRecipient(String recipient) {
        var identity = UserIdentity.of(recipient);
        return identity.getEmail()
                .map(email -> UserIdentity.anonymousWithEmail(email.toLowerCase(Locale.ROOT))
                        .name())
                .orElse(recipient);
    }
}
