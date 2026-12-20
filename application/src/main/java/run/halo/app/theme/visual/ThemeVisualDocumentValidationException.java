package run.halo.app.theme.visual;

import lombok.Getter;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Raised when a visual document does not satisfy its manifest contract. */
@Getter
public class ThemeVisualDocumentValidationException extends ResponseStatusException {

    private final String path;

    private final String validationMessage;

    public ThemeVisualDocumentValidationException(String path, String validationMessage) {
        super(
                HttpStatus.UNPROCESSABLE_ENTITY,
                "Invalid theme visual document at " + path + ": " + validationMessage,
                null,
                "problemDetail.theme.visual.invalidDocument",
                new Object[] {path, validationMessage});
        this.path = path;
        this.validationMessage = validationMessage;
    }
}
