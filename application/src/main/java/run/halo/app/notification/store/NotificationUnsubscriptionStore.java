package run.halo.app.notification.store;

import reactor.core.publisher.Mono;

/**
 * Persistence store for recipient notification opt-outs.
 *
 * @since 2.28.0
 */
public interface NotificationUnsubscriptionStore {

    Mono<Boolean> isUnsubscribed(String recipient, String reasonType);

    Mono<Void> unsubscribe(String recipient, String reasonType);

    Mono<Void> resubscribe(String recipient, String reasonType);
}
