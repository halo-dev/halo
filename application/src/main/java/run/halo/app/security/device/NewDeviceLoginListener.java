package run.halo.app.security.device;

import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import run.halo.app.core.extension.Device;
import run.halo.app.notification.NotificationCenter;
import run.halo.app.notification.NotificationContext;
import run.halo.app.notification.ReasonAttributes;
import run.halo.app.notification.UserIdentity;

/**
 * Sends a notification when a new device logs in. Listens for {@link NewDeviceLoginEvent} asynchronously.
 *
 * @author guqing
 * @since 2.17.0
 */
@Component
@RequiredArgsConstructor
public class NewDeviceLoginListener {
    private static final String REASON_TYPE = "new-device-login";
    private static final DateTimeFormatter DATE_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss O").withZone(ZoneOffset.systemDefault());
    private final NotificationCenter notificationCenter;

    @EventListener
    Mono<Void> onApplicationEvent(NewDeviceLoginEvent event) {
        return sendNewDeviceNotification(event.getDevice());
    }

    Mono<Void> sendNewDeviceNotification(Device device) {
        var principalName = device.getSpec().getPrincipalName();
        return notificationCenter.send(builder -> {
            var attributes = new ReasonAttributes();
            attributes.put("principalName", principalName);
            attributes.put("os", device.getStatus().getOs());
            attributes.put("browser", device.getStatus().getBrowser());
            attributes.put("ipAddress", device.getSpec().getIpAddress());
            attributes.put(
                    "loginTime", DATE_TIME_FORMATTER.format(device.getSpec().getLastAuthenticatedTime()));
            builder.reasonType(REASON_TYPE)
                    .recipient(UserIdentity.of(principalName))
                    .attributes(attributes)
                    .subject(NotificationContext.Subject.builder()
                            .apiVersion(Device.GROUP + "/" + Device.VERSION)
                            .kind(Device.KIND)
                            .name(device.getMetadata().getName())
                            .title("在新设备上登录")
                            .build());
        });
    }
}
