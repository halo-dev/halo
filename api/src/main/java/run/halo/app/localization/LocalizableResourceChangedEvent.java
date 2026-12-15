package run.halo.app.localization;

import java.util.Objects;
import org.springframework.context.ApplicationEvent;
import run.halo.app.extension.Ref;
import run.halo.app.plugin.SharedEvent;

/**
 * Explicit business notification for a non-Extension localizable resource, published by its owner after committing a
 * change.
 *
 * <p>Consumers reload the current record through its {@link LocalizableDataSource} before acting; the event carries
 * only the stable {@link Ref} identity and transition kind, without mutable content or authorization. Halo broadcasts
 * this shared event to started plugins without intercepting database writes.
 *
 * <pre>{@code
 * var ref = Ref.of(String.valueOf(productId), PRODUCT_GVK);
 * eventPublisher.publishEvent(new LocalizableResourceChangedEvent(ref, LocalizableResourceChangedEvent.Change.UPDATED));
 * }</pre>
 *
 * @see LocalizableDataSource
 * @since 2.28.0
 */
@SharedEvent
public final class LocalizableResourceChangedEvent extends ApplicationEvent {
    private final Ref subject;
    private final Change change;

    /**
     * Creates a committed business notification.
     *
     * @param subject stable resource identity with non-blank kind and name
     * @param change business transition that occurred
     * @throws NullPointerException if {@code subject} or {@code change} is null
     * @throws IllegalArgumentException if {@code subject} lacks kind or name
     */
    public LocalizableResourceChangedEvent(Ref subject, Change change) {
        super(copyValidatedRef(subject));
        this.subject = (Ref) getSource();
        this.change = Objects.requireNonNull(change, "Change type is required");
    }

    private static Ref copyValidatedRef(Ref source) {
        Objects.requireNonNull(source, "Subject reference is required");
        if (source.getKind() == null || source.getKind().isBlank()) {
            throw new IllegalArgumentException("Subject kind is required");
        }
        if (source.getName() == null || source.getName().isBlank()) {
            throw new IllegalArgumentException("Subject name is required");
        }
        return copyRef(source);
    }

    private static Ref copyRef(Ref source) {
        var copy = new Ref();
        copy.setGroup(source.getGroup());
        copy.setVersion(source.getVersion());
        copy.setKind(source.getKind());
        copy.setName(source.getName());
        return copy;
    }

    /**
     * Gets a defensive copy of the stable resource identity.
     *
     * @return non-null resource reference
     */
    public Ref subject() {
        return copyRef(subject);
    }

    /**
     * Gets the committed business transition.
     *
     * @return non-null change kind
     */
    public Change change() {
        return change;
    }

    /** Explicit committed business transitions, not inferred from database operations. */
    public enum Change {
        /** The source became publicly readable. */
        PUBLISHED,
        /** An already public source changed. */
        UPDATED,
        /** The source was deleted or became unavailable to public readers. */
        DELETED
    }
}
