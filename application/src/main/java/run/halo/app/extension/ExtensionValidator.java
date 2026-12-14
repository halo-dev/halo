package run.halo.app.extension;

/**
 * Validates an extension before it is persisted.
 *
 * <p>Implementations are invoked by {@link ExtensionConverter} after JSON schema validation, so they can enforce
 * invariants that cannot be expressed in the schema.
 */
public interface ExtensionValidator {

    /** Whether this validator applies to the given extension type. */
    boolean supports(Class<? extends Extension> extensionType);

    /**
     * Validates the extension.
     *
     * @param extension the extension to validate, never {@code null}
     * @throws run.halo.app.extension.exception.ExtensionException when the extension is invalid
     */
    void validate(Extension extension);
}
