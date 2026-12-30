package run.halo.app.theme.visual;

import lombok.Getter;

/** Raised when a theme visual manifest is invalid. */
@Getter
public class ThemeVisualValidationException extends IllegalArgumentException {

    private final String path;

    public ThemeVisualValidationException(String path, String message) {
        super(path + ": " + message);
        this.path = path;
    }
}
