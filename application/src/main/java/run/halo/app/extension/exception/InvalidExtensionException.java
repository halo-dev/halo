package run.halo.app.extension.exception;

import org.springframework.http.HttpStatus;
import run.halo.app.extension.GroupVersionKind;

/** Thrown when an extension violates a semantic invariant that cannot be expressed by its JSON schema. */
public class InvalidExtensionException extends ExtensionException {

    public InvalidExtensionException(GroupVersionKind gvk, String field, String message) {
        super(
                HttpStatus.BAD_REQUEST,
                "Invalid " + gvk.kind() + " field " + field + ": " + message,
                null,
                "problemDetail.extension.invalid",
                new Object[] {gvk.kind(), field, message});
    }
}
