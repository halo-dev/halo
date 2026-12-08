package run.halo.app.notification;

import java.util.function.Consumer;
import reactor.core.publisher.Mono;
import run.halo.app.core.extension.notification.Reason;
import run.halo.app.core.extension.notification.Subscription;

/**
 * Notification center to send and manage notifications.
 *
 * @author guqing
 * @since 2.10.0
 */
public interface NotificationCenter {

    /**
     * Sends a notification directly to the specified recipients without requiring persisted reasons or subscriptions.
     *
     * @param request notification request must not be null
     * @return completion signal
     * @since 2.28.0
     */
    Mono<Void> send(NotificationRequest request);

    /**
     * Convenience overload to build and send a {@link NotificationRequest}.
     *
     * @param customizer builder customizer must not be null
     * @return completion signal
     * @since 2.28.0
     */
    default Mono<Void> send(Consumer<NotificationRequest.Builder> customizer) {
        var builder = NotificationRequest.builder();
        customizer.accept(builder);
        return send(builder.build());
    }

    /**
     * Notifies the subscriber with the given reason.
     *
     * @param reason reason to notify
     * @deprecated since 2.28.0, use {@link #send(NotificationRequest)} instead.
     */
    @Deprecated(since = "2.28.0", forRemoval = true)
    Mono<Void> notify(Reason reason);

    /**
     * Subscribes to the given subject with the given reason.
     *
     * @param subscriber subscriber to subscribe to
     * @param reason interest reason to subscribe
     * @return a subscription
     * @deprecated since 2.28.0, subscriptions have been removed in favor of direct notifications via
     *     {@link #send(NotificationRequest)}.
     */
    @Deprecated(since = "2.28.0", forRemoval = true)
    Mono<Subscription> subscribe(Subscription.Subscriber subscriber, Subscription.InterestReason reason);

    /**
     * Unsubscribes by the given subject.
     *
     * @param subscriber subscriber to unsubscribe
     * @deprecated since 2.28.0, subscriptions have been removed.
     */
    @Deprecated(since = "2.28.0", forRemoval = true)
    Mono<Void> unsubscribe(Subscription.Subscriber subscriber);

    /**
     * Unsubscribes by the given subject and reason.
     *
     * @param subscriber subscriber to unsubscribe
     * @param reason reason to unsubscribe
     * @deprecated since 2.28.0, subscriptions have been removed.
     */
    @Deprecated(since = "2.28.0", forRemoval = true)
    Mono<Void> unsubscribe(Subscription.Subscriber subscriber, Subscription.InterestReason reason);
}
