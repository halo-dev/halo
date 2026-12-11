package run.halo.app.notification.endpoint;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import org.apache.commons.lang3.StringUtils;
import run.halo.app.notification.store.NotificationRecord;

/**
 * Flat notification representation returned by the v1beta1 UC notification API.
 *
 * @since 2.28.0
 */
public record UserNotification(
        @Schema(requiredMode = REQUIRED) String name,
        @Schema(requiredMode = REQUIRED) String recipient,
        String reasonType,
        @Schema(requiredMode = REQUIRED) String title,
        @Schema(requiredMode = REQUIRED) String rawContent,
        @Schema(requiredMode = REQUIRED) String htmlContent,
        @Schema(requiredMode = REQUIRED) boolean unread,
        Instant lastReadAt,
        @Schema(requiredMode = REQUIRED) Instant createdAt) {

    public static UserNotification from(NotificationRecord record) {
        return new UserNotification(
                record.getName(),
                record.getRecipient(),
                record.getReasonType(),
                record.getTitle(),
                StringUtils.defaultString(record.getRawContent()),
                StringUtils.defaultString(record.getHtmlContent()),
                record.isUnread(),
                record.getLastReadAt(),
                record.getCreatedAt());
    }
}
