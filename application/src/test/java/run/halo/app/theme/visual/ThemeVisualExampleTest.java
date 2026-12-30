package run.halo.app.theme.visual;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

class ThemeVisualExampleTest {

    @Test
    void exampleThemeShouldLoad() {
        var themePath = locateExampleTheme();
        assertThat(themePath).isDirectory();

        var manifest = ThemeVisualLoader.load(themePath, "theme-visual-example");

        assertThat(manifest).isPresent();
        assertThat(manifest.get().getMetadata().getName()).isEqualTo("theme-visual-example");
        assertThat(manifest.get().getSpec().getSections())
                .extracting("type")
                .containsExactly("hero", "features", "cta");
        assertThat(manifest.get().getSpec().getTemplates()).extracting("name").containsExactly("index");
    }

    private static Path locateExampleTheme() {
        var current = Path.of("").toAbsolutePath();
        var direct = current.resolve("docs/design/theme-visual-example");
        if (Files.isDirectory(direct)) {
            return direct;
        }
        return current.getParent().resolve("docs/design/theme-visual-example");
    }
}
