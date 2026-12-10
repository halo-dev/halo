package run.halo.app.infra.ui;

import org.springframework.http.HttpStatus;
import run.halo.app.extension.exception.ExtensionException;

/** Thrown when a built-in UI theme is modified or deleted through the extension API. */
public class UIThemeProtectedException extends ExtensionException {

    public UIThemeProtectedException(String name) {
        super(
                HttpStatus.FORBIDDEN,
                "Built-in UI theme " + name + " cannot be modified or deleted.",
                null,
                "problemDetail.uiTheme.builtinProtected",
                new Object[] {name});
    }
}
