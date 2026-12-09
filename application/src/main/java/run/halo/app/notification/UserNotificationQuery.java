package run.halo.app.notification;

import java.util.List;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;
import org.springframework.web.server.ServerWebExchange;
import run.halo.app.extension.router.SortableRequest;

/**
 * Legacy notification query object for the deprecated v1alpha1 endpoint.
 *
 * @author guqing
 * @since 2.10.0
 * @deprecated since 2.28.0, use the v1beta1 UC notification API with explicit query parameters instead.
 */
@Deprecated(since = "2.28.0", forRemoval = true)
public class UserNotificationQuery extends SortableRequest {

    private final String username;

    public UserNotificationQuery(ServerWebExchange exchange, String username) {
        super(exchange);
        this.username = username;
    }

    public String getUsername() {
        return username;
    }

    /** Extracts optional {@code spec.unread} boolean filter from legacy {@code fieldSelector} query params. */
    public @Nullable Boolean getUnread() {
        List<String> selectors = getFieldSelector();
        if (selectors == null) {
            return null;
        }
        for (String selector : selectors) {
            if (StringUtils.isBlank(selector)) {
                continue;
            }
            for (String token : selector.split(",")) {
                var trimmed = token.trim();
                if (trimmed.startsWith("spec.unread=")) {
                    var value = trimmed.substring("spec.unread=".length()).trim();
                    if ("true".equalsIgnoreCase(value)) {
                        return true;
                    }
                    if ("false".equalsIgnoreCase(value)) {
                        return false;
                    }
                } else if (trimmed.startsWith("spec.unread!=")) {
                    var value = trimmed.substring("spec.unread!=".length()).trim();
                    if ("true".equalsIgnoreCase(value)) {
                        return false;
                    }
                    if ("false".equalsIgnoreCase(value)) {
                        return true;
                    }
                }
            }
        }
        return null;
    }
}
