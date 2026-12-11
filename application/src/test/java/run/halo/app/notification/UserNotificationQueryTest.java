package run.halo.app.notification;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;

/** Tests for {@link UserNotificationQuery}. */
@SuppressWarnings("removal")
class UserNotificationQueryTest {

    @Test
    void parsesSpecUnreadFieldSelectors() {
        assertThat(queryWithSelector("spec.unread=true").getUnread()).isTrue();
        assertThat(queryWithSelector("spec.unread=false").getUnread()).isFalse();
        assertThat(queryWithSelector("spec.unread!=true").getUnread()).isFalse();
        assertThat(queryWithSelector("spec.unread!=false").getUnread()).isTrue();
        assertThat(queryWithSelector("other=1,spec.unread=true").getUnread()).isTrue();
        assertThat(queryWithSelector("spec.unread=unknown").getUnread()).isNull();
        assertThat(queryWithSelector(null).getUnread()).isNull();
        assertThat(queryWithSelector("spec.unread=true").getUsername()).isEqualTo("alice");
    }

    private static UserNotificationQuery queryWithSelector(String fieldSelector) {
        var uri = fieldSelector == null ? "/notifications" : "/notifications?fieldSelector=" + fieldSelector;
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get(uri).build());
        return new UserNotificationQuery(exchange, "alice");
    }
}
