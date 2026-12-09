package run.halo.app.notification.store;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

/**
 * R2DBC entity representing an opt-out record for a recipient and reason type.
 *
 * @since 2.28.0
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Table("notification_unsubscriptions")
public class NotificationUnsubscription {

    private String recipient;

    @Column("reason_type")
    private String reasonType;

    @Column("created_at")
    private Instant createdAt;
}
