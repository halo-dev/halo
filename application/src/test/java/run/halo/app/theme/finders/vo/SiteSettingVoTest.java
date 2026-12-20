package run.halo.app.theme.finders.vo;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;

/** Tests for {@link SiteSettingVo}. */
class SiteSettingVoTest {

    @Test
    void usesDarkLogoWhenConfigured() {
        var site = SiteSettingVo.from(Map.of("basic", "{\"logo\":\"/logo.png\",\"darkLogo\":\"/dark-logo.png\"}"));

        assertThat(site.logo()).isEqualTo("/logo.png");
        assertThat(site.darkLogo()).isEqualTo("/dark-logo.png");
    }

    @Test
    void fallsBackToLogoWhenDarkLogoIsBlank() {
        var site = SiteSettingVo.from(Map.of("basic", "{\"logo\":\"/logo.png\",\"darkLogo\":\"  \"}"));

        assertThat(site.logo()).isEqualTo("/logo.png");
        assertThat(site.darkLogo()).isEqualTo("/logo.png");
    }

    @Test
    void keepsDarkLogoWhenLogoIsMissing() {
        var site = SiteSettingVo.from(Map.of("basic", "{\"darkLogo\":\"/dark-logo.png\"}"));

        assertThat(site.logo()).isNull();
        assertThat(site.darkLogo()).isEqualTo("/dark-logo.png");
    }
}
