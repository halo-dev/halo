package run.halo.app.theme.visual;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ThemeVisualLoaderTest {

    @TempDir
    Path themePath;

    @Test
    void shouldLoadValidVisualManifest() throws IOException {
        Files.writeString(themePath.resolve("visual.yaml"), validManifest());

        var visual = ThemeVisualLoader.load(themePath, "test-theme");

        assertThat(visual).isPresent();
        assertThat(visual.get().getMetadata().getName()).isEqualTo("test-theme");
        assertThat(visual.get().getSpec().getTemplates()).hasSize(1);
    }

    @Test
    void shouldReturnEmptyWhenNoVisualManifestExists() {
        assertThat(ThemeVisualLoader.load(themePath, "test-theme")).isEmpty();
    }

    @Test
    void shouldRejectMultipleVisualManifests() throws IOException {
        Files.writeString(themePath.resolve("visual.yaml"), validManifest());
        Files.writeString(themePath.resolve("visual-extra.yaml"), validManifest());

        assertThatThrownBy(() -> ThemeVisualLoader.load(themePath, "test-theme"))
                .isInstanceOf(ThemeVisualValidationException.class)
                .hasMessageContaining("at most one ThemeVisual");
    }

    @Test
    void shouldRejectMismatchedThemeName() throws IOException {
        Files.writeString(
                themePath.resolve("visual.yaml"), validManifest().replace("name: test-theme", "name: other-theme"));

        assertThatThrownBy(() -> ThemeVisualLoader.load(themePath, "test-theme"))
                .isInstanceOf(ThemeVisualValidationException.class)
                .hasMessageContaining("metadata.name");
    }

    private static String validManifest() {
        return """
                apiVersion: theme.halo.run/v1alpha1
                kind: ThemeVisual
                metadata:
                  name: test-theme
                spec:
                  schemaVersion: 1
                  templates:
                    - name: index
                      label: Home
                      storage:
                        type: theme-visual
                        key: index
                """;
    }
}
