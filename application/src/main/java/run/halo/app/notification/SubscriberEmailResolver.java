package run.halo.app.notification;

import reactor.core.publisher.Mono;

/**
 * Resolves an email address for a {@link UserIdentity} notification recipient.
 *
 * @author guqing
 * @since 2.10.0
 */
public interface SubscriberEmailResolver {

    Mono<String> resolve(UserIdentity identity);
}
