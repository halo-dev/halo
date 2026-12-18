package run.halo.app.core.extension;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ThemeVisualTest {

    @Test
    void shouldExposeStableGvk() {
        assertThat(ThemeVisual.GVK.group()).isEqualTo("theme.halo.run");
        assertThat(ThemeVisual.GVK.version()).isEqualTo("v1alpha1");
        assertThat(ThemeVisual.GVK.kind()).isEqualTo(ThemeVisual.KIND);
    }
}
