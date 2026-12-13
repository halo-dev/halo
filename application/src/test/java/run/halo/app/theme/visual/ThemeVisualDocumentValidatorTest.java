package run.halo.app.theme.visual;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import run.halo.app.core.extension.ThemeVisual;
import run.halo.app.extension.Metadata;
import run.halo.app.infra.utils.JacksonUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

class ThemeVisualDocumentValidatorTest {

    @Test
    void shouldApplyDefaultsWithoutMutatingTheDocument() throws Exception {
        var document = document("""
                {
                  "schemaVersion": 1,
                  "template": "index",
                  "sections": [
                    {"id": "hero-1", "type": "hero", "variant": "split", "settings": {}}
                  ]
                }
                """);
        var before = document.deepCopy();

        assertThatCode(() -> ThemeVisualDocumentValidator.validate(document, manifest(), template()))
                .doesNotThrowAnyException();

        assertThat(document).isEqualTo(before);
    }

    @Test
    void shouldPreserveAndSkipUnknownSectionsBlocksAndSettings() throws Exception {
        var document = document("""
                {
                  "schemaVersion": 1,
                  "template": "index",
                  "sections": [
                    {
                      "id": "unknown-1",
                      "type": "legacy",
                      "settings": {"anything": {"nested": true}},
                      "blocks": [{"id": "unknown-block-1", "type": "legacy-block", "settings": {"x": 1}}]
                    },
                    {
                      "id": "hero-1",
                      "type": "hero",
                      "settings": {"title": "Hello", "unknownSetting": "kept"},
                      "blocks": [{"id": "block-1", "type": "removed-block", "settings": {"raw": true}}]
                    }
                  ]
                }
                """);

        assertThatCode(() -> ThemeVisualDocumentValidator.validate(document, manifest(), template()))
                .doesNotThrowAnyException();
        assertThat(document.at("/sections/0/settings/anything/nested").asBoolean())
                .isTrue();
        assertThat(document.at("/sections/1/settings/unknownSetting").asString())
                .isEqualTo("kept");
        assertThat(document.at("/sections/1/blocks/0/type").asString()).isEqualTo("removed-block");
    }

    @Test
    void shouldRejectDuplicateIds() throws Exception {
        var document = document("""
                {
                  "schemaVersion": 1,
                  "template": "index",
                  "sections": [
                    {"id": "same", "type": "hero", "settings": {"title": "One"}},
                    {"id": "same", "type": "hero", "settings": {"title": "Two"}}
                  ]
                }
                """);

        assertValidationError(document, "sections[1].id");
    }

    @Test
    void shouldRejectDuplicateBlockIdsAcrossSections() throws Exception {
        var document = document("""
                {
                  "schemaVersion": 1,
                  "template": "index",
                  "sections": [
                    {
                      "id": "hero-1",
                      "type": "hero",
                      "settings": {"title": "One"},
                      "blocks": [{"id": "same", "type": "slide", "settings": {"title": "Slide"}}]
                    },
                    {
                      "id": "hero-2",
                      "type": "hero",
                      "settings": {"title": "Two"},
                      "blocks": [{"id": "same", "type": "slide", "settings": {"title": "Slide"}}]
                    }
                  ]
                }
                """);

        assertValidationError(document, "sections[1].blocks[0].id");
    }

    @Test
    void shouldAcceptZeroAndFalseAsPresentRequiredValues() throws Exception {
        var document = document("""
                {
                  "schemaVersion": 1,
                  "template": "index",
                  "sections": [
                    {"id": "hero-1", "type": "hero", "settings": {"title": "Hello", "count": 0, "enabled": false}}
                  ]
                }
                """);

        assertThatCode(() -> ThemeVisualDocumentValidator.validate(document, manifest(), template()))
                .doesNotThrowAnyException();
    }

    @Test
    void shouldRejectMissingRequiredValues() throws Exception {
        var document = document("""
                {
                  "schemaVersion": 1,
                  "template": "index",
                  "sections": [{"id": "hero-1", "type": "hero"}]
                }
                """);
        var manifest = manifest();
        ((Map<?, ?>) manifest.getSpec().getSections().getFirst().getFields().getFirst()).remove("value");

        assertValidationError(document, "sections[0].settings.title", manifest);
    }

    @Test
    void shouldValidateOptionsAndUnsafeUrls() throws Exception {
        var invalidOption = document("""
                {
                  "schemaVersion": 1,
                  "template": "index",
                  "sections": [
                    {"id": "hero-1", "type": "hero", "settings": {"title": "Hello", "align": "center"}}
                  ]
                }
                """);
        assertValidationError(invalidOption, "sections[0].settings.align");

        var unsafeUrl = document("""
                {
                  "schemaVersion": 1,
                  "template": "index",
                  "sections": [
                    {"id": "hero-1", "type": "hero", "settings": {"title": "Hello", "image": "data:text/html,x"}}
                  ]
                }
                """);
        assertValidationError(unsafeUrl, "sections[0].settings.image");
    }

    @Test
    void shouldCountHiddenSectionsTowardTheLimit() throws Exception {
        var document = document("""
                {
                  "schemaVersion": 1,
                  "template": "index",
                  "sections": [
                    {"id": "hero-1", "type": "hero", "hidden": true, "settings": {"title": "One"}},
                    {"id": "hero-2", "type": "hero", "settings": {"title": "Two"}},
                    {"id": "hero-3", "type": "hero", "settings": {"title": "Three"}}
                  ]
                }
                """);
        var limited = manifest();
        limited.getSpec().getSections().getFirst().setLimit(2);

        assertValidationError(document, "sections[2].type", limited);
    }

    @Test
    void shouldRejectUnsupportedSchemaAndWrongTemplate() throws Exception {
        assertValidationError(document("""
                        {"schemaVersion": 2, "template": "index", "sections": []}
                        """), "schemaVersion");
        assertValidationError(document("""
                        {"schemaVersion": 1, "template": "other", "sections": []}
                        """), "template");
    }

    @Test
    void shouldResolveDocumentVariantDefaults() throws Exception {
        var document = document("""
                {
                  "schemaVersion": 1,
                  "template": "index",
                  "sections": [
                    {"id": "hero-1", "type": "hero", "settings": {"title": "Hello"}}
                  ]
                }
                """);

        assertThatCode(() -> ThemeVisualDocumentValidator.validate(document, manifest(), template()))
                .doesNotThrowAnyException();
        assertThat(ThemeVisualDocumentValidator.resolveVariant(
                        manifest().getSpec().getSections().getFirst(), null))
                .isEqualTo("split");
    }

    @Test
    void shouldCreateInitialDocumentWithStableShapeAndUniqueIds() {
        var initial = ThemeVisualDocumentValidator.createInitialDocument(template());

        assertThat(initial.get("schemaVersion").asInt()).isEqualTo(1);
        assertThat(initial.get("template").asString()).isEqualTo("index");
        assertThat(initial.get("sections").size()).isEqualTo(1);
        assertThat(initial.at("/sections/0/id").asString()).isNotBlank();
        assertThat(initial.at("/sections/0/type").asString()).isEqualTo("hero");
        assertThat(initial.at("/sections/0/settings/title").asString()).isEqualTo("Default title");
    }

    private static void assertValidationError(JsonNode document, String path) {
        assertValidationError(document, path, manifest());
    }

    private static void assertValidationError(JsonNode document, String path, ThemeVisual manifest) {
        assertThatThrownBy(() -> ThemeVisualDocumentValidator.validate(document, manifest, template()))
                .isInstanceOfSatisfying(ThemeVisualDocumentValidationException.class, error -> {
                    assertThat(error.getPath()).isEqualTo(path);
                    assertThat(error.getStatusCode().value()).isEqualTo(422);
                });
    }

    private static ObjectNode document(String json) throws Exception {
        return (ObjectNode) JacksonUtils.MAPPER.readTree(json);
    }

    private static ThemeVisual manifest() {
        var section = new ThemeVisual.Section();
        section.setType("hero");
        section.setLabel("Hero");
        section.setLimit(3);
        section.setDefaultVariant("split");
        section.setVariants(List.of(variant("split", "Split"), variant("centered", "Centered")));
        section.setFields(List.of(
                field("text", "title", Map.of("validation", "required", "value", "Default title")),
                field("number", "count", Map.of()),
                field("switch", "enabled", Map.of()),
                field(
                        "select",
                        "align",
                        Map.of(
                                "options",
                                List.of(
                                        Map.of("label", "Left", "value", "left"),
                                        Map.of("label", "Right", "value", "right")))),
                field("attachment", "image", Map.of())));

        var slide = new ThemeVisual.Block();
        slide.setType("slide");
        slide.setLabel("Slide");
        slide.setLimit(2);
        slide.setFields(List.of(field("text", "title", Map.of("validation", "required"))));
        slide.setDefaultItems(List.of(Map.of("title", "Default slide")));
        section.setBlocks(List.of(slide));

        var defaultSection = new ThemeVisual.SectionInstance();
        defaultSection.setType("hero");
        defaultSection.setSettings(Map.of("title", "Default title"));

        var template = new ThemeVisual.Template();
        template.setName("index");
        template.setLabel("Home");
        var storage = new ThemeVisual.Storage();
        storage.setType(ThemeVisual.STORAGE_TYPE_THEME_VISUAL);
        storage.setKey("index");
        template.setStorage(storage);
        template.setSections(List.of("hero"));
        template.setDefaultSections(List.of(defaultSection));

        var spec = new ThemeVisual.ThemeVisualSpec();
        spec.setSchemaVersion(ThemeVisual.CURRENT_SCHEMA_VERSION);
        spec.setSections(List.of(section));
        spec.setTemplates(List.of(template));

        var manifest = new ThemeVisual();
        var metadata = new Metadata();
        metadata.setName("test-theme");
        manifest.setMetadata(metadata);
        manifest.setSpec(spec);
        return manifest;
    }

    private static ThemeVisual.Template template() {
        return manifest().getSpec().getTemplates().getFirst();
    }

    private static ThemeVisual.Variant variant(String value, String label) {
        var variant = new ThemeVisual.Variant();
        variant.setValue(value);
        variant.setLabel(label);
        return variant;
    }

    private static Map<String, Object> field(String type, String name, Map<String, Object> extra) {
        var field = new LinkedHashMap<String, Object>();
        field.put("$formkit", type);
        field.put("name", name);
        field.put("label", name);
        field.putAll(extra);
        return field;
    }
}
