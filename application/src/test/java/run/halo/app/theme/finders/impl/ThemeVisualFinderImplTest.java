package run.halo.app.theme.finders.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import run.halo.app.core.extension.ThemeVisual;
import run.halo.app.extension.ConfigMap;
import run.halo.app.extension.ReactiveExtensionClient;
import run.halo.app.infra.SystemConfigFetcher;
import run.halo.app.infra.SystemSetting;

@ExtendWith(MockitoExtension.class)
class ThemeVisualFinderImplTest {

    @Mock
    ReactiveExtensionClient client;

    @Mock
    SystemConfigFetcher systemConfigFetcher;

    @InjectMocks
    ThemeVisualFinderImpl finder;

    @Test
    void shouldResolveVisibleSectionsAndEffectiveSettings() {
        activeTheme("demo");
        when(client.fetch(ThemeVisual.class, "demo")).thenReturn(Mono.just(manifest()));
        when(client.fetch(ConfigMap.class, "theme-visual-demo")).thenReturn(Mono.just(configMap("index", """
                        {
                          "schemaVersion": 1,
                          "template": "index",
                          "sections": [
                            {
                              "id": "removed-1",
                              "type": "removed",
                              "settings": {}
                            },
                            {
                              "id": "hero-1",
                              "type": "hero",
                              "variant": "removed-variant",
                              "settings": {
                                "description": "Stored description",
                                "extra": "kept"
                              },
                              "blocks": [
                                {
                                  "id": "slide-1",
                                  "type": "slide",
                                  "settings": {}
                                },
                                {
                                  "id": "removed-block-1",
                                  "type": "removed-block",
                                  "settings": {}
                                }
                              ]
                            },
                            {
                              "id": "features-1",
                              "type": "features",
                              "hidden": true,
                              "settings": {}
                            }
                          ]
                        }
                        """)));

        StepVerifier.create(finder.get())
                .assertNext(visual -> {
                    assertThat(visual.getTemplate()).isEqualTo("index");
                    assertThat(visual.getSections()).hasSize(1);
                    var section = visual.getSections().getFirst();
                    assertThat(section.getId()).isEqualTo("hero-1");
                    assertThat(section.getType()).isEqualTo("hero");
                    assertThat(section.getVariant()).isEqualTo("split");
                    assertThat(section.getSettings())
                            .containsEntry("title", "Default title")
                            .containsEntry("description", "Stored description")
                            .containsEntry("extra", "kept");
                    assertThat(section.getSettings()).containsKey("subtitle");
                    assertThat(section.getSettings().get("subtitle")).isNull();
                    assertThat(section.getBlocks()).hasSize(1);
                    assertThat(section.getBlocks().getFirst().getSettings())
                            .containsEntry("caption", "Default caption");
                })
                .verifyComplete();
    }

    @Test
    void shouldUseDefaultSectionsWhenDocumentIsMissing() {
        activeTheme("demo");
        when(client.fetch(ThemeVisual.class, "demo")).thenReturn(Mono.just(manifest()));
        when(client.fetch(ConfigMap.class, "theme-visual-demo")).thenReturn(Mono.empty());

        StepVerifier.create(finder.get())
                .assertNext(visual -> {
                    assertThat(visual.getSections()).hasSize(1);
                    assertThat(visual.getSections().getFirst().getType()).isEqualTo("hero");
                    assertThat(visual.getSections().getFirst().getSettings()).containsEntry("title", "Default title");
                })
                .verifyComplete();
    }

    @Test
    void shouldReturnEmptyDocumentWithoutVisualManifest() {
        activeTheme("demo");
        when(client.fetch(ThemeVisual.class, "demo")).thenReturn(Mono.empty());

        StepVerifier.create(finder.get())
                .assertNext(visual -> {
                    assertThat(visual.getTemplate()).isEqualTo("index");
                    assertThat(visual.getSections()).isEmpty();
                })
                .verifyComplete();
    }

    @Test
    void shouldExposeSectionsAndTemplateShortcuts() {
        activeTheme("demo");
        when(client.fetch(ThemeVisual.class, "demo")).thenReturn(Mono.just(manifest()));
        when(client.fetch(ConfigMap.class, "theme-visual-demo")).thenReturn(Mono.empty());

        StepVerifier.create(finder.getTemplate()).expectNext("index").verifyComplete();

        StepVerifier.create(finder.getSections())
                .assertNext(sections -> assertThat(sections).extracting("type").containsExactly("hero"))
                .verifyComplete();
    }

    private void activeTheme(String name) {
        var themeSetting = new SystemSetting.Theme();
        themeSetting.setActive(name);
        when(systemConfigFetcher.fetch(SystemSetting.Theme.GROUP, SystemSetting.Theme.class))
                .thenReturn(Mono.just(themeSetting));
    }

    private static ThemeVisual manifest() {
        var hero = new ThemeVisual.Section();
        hero.setType("hero");
        hero.setLabel("Hero");
        hero.setDefaultVariant("split");
        var split = new ThemeVisual.Variant();
        split.setValue("split");
        split.setLabel("Split");
        hero.setVariants(List.of(split));
        hero.setFields(List.of(
                field("title", "Default title"),
                field("description", "Default description"),
                Map.of("$formkit", "text", "name", "subtitle")));
        var slide = new ThemeVisual.Block();
        slide.setType("slide");
        slide.setLabel("Slide");
        slide.setFields(List.of(field("caption", "Default caption")));
        hero.setBlocks(List.of(slide));

        var features = new ThemeVisual.Section();
        features.setType("features");
        features.setLabel("Features");
        features.setFields(List.of(field("title", "Features")));

        var heroInstance = new ThemeVisual.SectionInstance();
        heroInstance.setType("hero");
        var template = new ThemeVisual.Template();
        template.setName("index");
        template.setLabel("Home");
        template.setDefaultSections(List.of(heroInstance));
        var storage = new ThemeVisual.Storage();
        storage.setType(ThemeVisual.STORAGE_TYPE_THEME_VISUAL);
        storage.setKey("index");
        template.setStorage(storage);

        var spec = new ThemeVisual.ThemeVisualSpec();
        spec.setSchemaVersion(1);
        spec.setSections(List.of(hero, features));
        spec.setTemplates(List.of(template));
        var manifest = new ThemeVisual();
        manifest.setSpec(spec);
        return manifest;
    }

    private static Map<String, Object> field(String name, String value) {
        return Map.of("$formkit", "text", "name", name, "value", value);
    }

    private static ConfigMap configMap(String key, String document) {
        var configMap = new ConfigMap();
        configMap.setData(Map.of(key, document));
        return configMap;
    }
}
