package run.halo.app.notification;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Notification counts of a user.
 *
 * @param unread unread notification count
 * @param read read notification count
 */
public record UserNotificationStats(
        @Schema(requiredMode = REQUIRED) long unread,
        @Schema(requiredMode = REQUIRED) long read) {}
