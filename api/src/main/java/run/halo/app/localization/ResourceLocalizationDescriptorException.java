package run.halo.app.localization;

/**
 * Signals an invalid, ambiguous or conflicting resource localization descriptor.
 *
 * <p>Core and projectors must not swallow this error: a broken declaration is a deployment error, not a reason to
 * silently serve untranslated content.
 *
 * @since 2.28.0
 */
public class ResourceLocalizationDescriptorException extends IllegalStateException {
    /**
     * Creates an exception with a descriptive message.
     *
     * @param message description of the invalid declaration
     */
    public ResourceLocalizationDescriptorException(String message) {
        super(message);
    }

    /**
     * Creates an exception with a descriptive message and cause.
     *
     * @param message description of the invalid declaration
     * @param cause underlying descriptor failure
     */
    public ResourceLocalizationDescriptorException(String message, Throwable cause) {
        super(message, cause);
    }
}
