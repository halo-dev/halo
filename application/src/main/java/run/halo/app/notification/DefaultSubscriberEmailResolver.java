package run.halo.app.notification;

import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;
import org.springframework.util.Assert;
import reactor.core.publisher.Mono;
import run.halo.app.core.extension.User;
import run.halo.app.extension.ReactiveExtensionClient;

/**
 * Default implementation of {@link SubscriberEmailResolver}.
 *
 * <p>If the recipient is an anonymous identity ({@code anonymousUser#email}), the email is extracted directly;
 * otherwise the verified email of the matching Halo {@link User} is resolved.
 *
 * @author guqing
 * @since 2.10.0
 */
@Component
@RequiredArgsConstructor
public class DefaultSubscriberEmailResolver implements SubscriberEmailResolver {
    private final ReactiveExtensionClient client;

    @Override
    public Mono<String> resolve(UserIdentity identity) {
        Assert.notNull(identity, "UserIdentity must not be null");
        if (identity.isAnonymous()) {
            return Mono.fromSupplier(() -> identity.getEmail()
                    .filter(StringUtils::isNotBlank)
                    .orElseThrow(() -> new IllegalStateException("The recipient does not have an email")));
        }
        return client.fetch(User.class, identity.name())
                .filter(user -> user.getSpec().isEmailVerified())
                .mapNotNull(user -> user.getSpec().getEmail());
    }
}
