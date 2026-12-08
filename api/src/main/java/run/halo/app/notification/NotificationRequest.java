package run.halo.app.notification;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.util.Assert;

/**
 * Direct notification request carrying the reason type, explicit recipients, template attributes, and delivery options.
 *
 * @since 2.28.0
 */
public record NotificationRequest(
        String reasonType,
        Set<UserIdentity> recipients,
        Map<String, Object> attributes,
        NotificationContext.@Nullable Subject subject,
        boolean transactional) {

    public NotificationRequest {
        Assert.hasText(reasonType, "Reason type must not be blank");
        Assert.notEmpty(recipients, "Recipients must not be empty");
        recipients = Collections.unmodifiableSet(new LinkedHashSet<>(recipients));
        attributes =
                attributes == null ? Collections.emptyMap() : Collections.unmodifiableMap(new HashMap<>(attributes));
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private String reasonType;
        private final Set<UserIdentity> recipients = new LinkedHashSet<>();
        private final Map<String, Object> attributes = new HashMap<>();
        private NotificationContext.@Nullable Subject subject;
        private boolean transactional;

        public Builder reasonType(String reasonType) {
            this.reasonType = reasonType;
            return this;
        }

        public Builder recipient(UserIdentity recipient) {
            Assert.notNull(recipient, "Recipient must not be null");
            this.recipients.add(recipient);
            return this;
        }

        public Builder recipients(Collection<UserIdentity> recipients) {
            Assert.notNull(recipients, "Recipients must not be null");
            for (UserIdentity recipient : recipients) {
                Assert.notNull(recipient, "Recipient must not be null");
                this.recipients.add(recipient);
            }
            return this;
        }

        public Builder attribute(String key, @Nullable Object value) {
            Assert.hasText(key, "Attribute key must not be blank");
            this.attributes.put(key, value);
            return this;
        }

        public Builder attributes(@Nullable Map<String, Object> attributes) {
            if (attributes != null) {
                this.attributes.putAll(attributes);
            }
            return this;
        }

        public Builder subject(NotificationContext.@Nullable Subject subject) {
            this.subject = subject;
            return this;
        }

        /**
         * Marks this notification as transactional (e.g. verification codes, password reset links). Transactional
         * notifications bypass user opt-out/preferences, omit unsubscribe links, and are not stored in the on-site
         * notification inbox.
         */
        public Builder transactional(boolean transactional) {
            this.transactional = transactional;
            return this;
        }

        public NotificationRequest build() {
            return new NotificationRequest(reasonType, recipients, attributes, subject, transactional);
        }
    }
}
