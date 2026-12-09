package run.halo.app.notification;

import java.util.function.Consumer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Deprecated compatibility stub for {@link NotificationReasonEmitter}.
 *
 * <p>Reasons and subscriptions are no longer persisted. Plugins should migrate to
 * {@link NotificationCenter#send(NotificationRequest)}.
 *
 * @author guqing
 * @since 2.10.0
 * @deprecated since 2.28.0, use {@link NotificationCenter#send(NotificationRequest)} instead.
 */
@Slf4j
@Component
@Deprecated(since = "2.28.0", forRemoval = true)
public class DefaultNotificationReasonEmitter implements NotificationReasonEmitter {

    @Override
    public Mono<Void> emit(String reasonType, Consumer<ReasonPayload.ReasonPayloadBuilder> builder) {
        log.warn(
                "NotificationReasonEmitter#emit(reasonType={}) is deprecated and no longer delivers notifications "
                        + "because reasons and subscriptions have been removed. Please migrate to "
                        + "NotificationCenter#send(NotificationRequest).",
                reasonType);
        return Mono.empty();
    }
}
