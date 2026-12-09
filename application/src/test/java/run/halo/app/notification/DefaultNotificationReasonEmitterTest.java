package run.halo.app.notification;

import org.junit.jupiter.api.Test;
import reactor.test.StepVerifier;

/**
 * Tests for {@link DefaultNotificationReasonEmitter}.
 *
 * @author guqing
 * @since 2.10.0
 */
@SuppressWarnings("removal")
class DefaultNotificationReasonEmitterTest {

    @Test
    void deprecatedEmitCompletesWithoutError() {
        var emitter = new DefaultNotificationReasonEmitter();
        StepVerifier.create(emitter.emit("fake-reason-type", builder -> {})).verifyComplete();
    }
}
