package run.halo.app.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Tests for {@link NotificationRequest}. */
class NotificationRequestTest {

    @Test
    void buildsImmutableRequestWithDefaultsAndOptions() {
        var subject = NotificationContext.Subject.builder()
                .apiVersion("content.halo.run/v1alpha1")
                .kind("Post")
                .name("post-1")
                .title("Hello")
                .url("https://example.com/posts/1")
                .build();

        var request = NotificationRequest.builder()
                .reasonType("new-comment-on-post")
                .recipient(UserIdentity.of("alice"))
                .recipients(List.of(UserIdentity.of("bob"), UserIdentity.of("alice")))
                .attribute("key1", "value1")
                .attributes(Map.of("key2", 42))
                .subject(subject)
                .transactional(true)
                .build();

        assertThat(request.reasonType()).isEqualTo("new-comment-on-post");
        assertThat(request.recipients()).containsExactly(UserIdentity.of("alice"), UserIdentity.of("bob"));
        assertThat(request.attributes()).containsEntry("key1", "value1").containsEntry("key2", 42);
        assertThat(request.subject()).isEqualTo(subject);
        assertThat(request.transactional()).isTrue();

        assertThatThrownBy(() -> request.recipients().add(UserIdentity.of("carol")))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> request.attributes().put("key3", "v3"))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void validatesRequiredFields() {
        assertThatThrownBy(() -> NotificationRequest.builder()
                        .recipient(UserIdentity.of("alice"))
                        .build())
                .isInstanceOf(IllegalArgumentException.class);

        assertThatThrownBy(() -> NotificationRequest.builder()
                        .reasonType("new-comment-on-post")
                        .build())
                .isInstanceOf(IllegalArgumentException.class);

        var nullAttrRequest =
                new NotificationRequest("rt", java.util.Set.of(UserIdentity.of("alice")), null, null, false);
        assertThat(nullAttrRequest.attributes()).isEmpty();
    }
}
