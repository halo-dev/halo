package run.halo.app.notification.store;

import java.time.Instant;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;

/**
 * R2DBC entity representing an on-site notification stored in the {@code notifications} table.
 *
 * @since 2.28.0
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Table("notifications")
public class NotificationRecord {

    @Id
    private String name;

    private String recipient;

    @Column("reason_type")
    private String reasonType;

    private String title;

    @Column("raw_content")
    private String rawContent;

    @Column("html_content")
    private String htmlContent;

    private boolean unread;

    @Column("last_read_at")
    private Instant lastReadAt;

    @Column("created_at")
    private Instant createdAt;
}
