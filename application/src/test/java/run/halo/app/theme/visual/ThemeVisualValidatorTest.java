package run.halo.app.theme.visual;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import run.halo.app.core.extension.ThemeVisual;
import run.halo.app.extension.Metadata;

class ThemeVisualValidatorTest {

    private static final String THEME_NAME = "test-theme";

    @Test
    void shouldAcceptValidManifest() {
        assertThatCode(() -> ThemeVisualValidator.validate(validVisual(), THEME_NAME))
                .doesNotThrowAnyException();
    }

    @Test
    void shouldAcceptSinglePageStorageWithoutKey() {
        var visual = validVisual();
        visual.getSpec().getTemplates().get(0).setStorage(storage("single-page", null));

        assertThatCode(() -> ThemeVisualValidator.validate(visual, THEME_NAME)).doesNotThrowAnyException();
    }

    @Test
    void shouldRejectThemeNameMismatch() {
        var visual = validVisual();
        visual.getMetadata().setName("another-theme");

        assertInvalid(visual, "metadata.name");
    }

    @Test
    void shouldRejectUnsupportedSchemaVersion() {
        var visual = validVisual();
        visual.getSpec().setSchemaVersion(2);

        assertInvalid(visual, "spec.schemaVersion");
    }

    @Test
    void shouldRejectDuplicateSectionType() {
        var visual = validVisual();
        visual.getSpec().getSections().add(section("hero"));

        assertInvalid(visual, "spec.sections[2].type");
    }

    @Test
    void shouldRejectUnknownTemplateSection() {
        var visual = validVisual();
        visual.getSpec().getTemplates().get(0).setSections(List.of("hero", "missing"));

        assertInvalid(visual, "spec.templates[0].sections[1]");
    }

    @Test
    void shouldRejectUnsafeSectionTemplatePath() {
        var visual = validVisual();
        visual.getSpec().getSections().get(0).setTemplate("sections/../secret");

        assertInvalid(visual, "spec.sections[0].template");
    }

    @Test
    void shouldRejectCustomFieldContract() {
        var visual = validVisual();
        var field = field("text", "subtitle", Map.of());
        field.put("type", "text");
        visual.getSpec().getSections().get(0).setFields(List.of(field));

        assertInvalid(visual, "spec.sections[0].fields[0].type");
    }

    @Test
    void shouldRejectUnsupportedFormKitInput() {
        var visual = validVisual();
        visual.getSpec().getSections().get(0).setFields(List.of(field("rich-text", "body", Map.of())));

        assertInvalid(visual, "spec.sections[0].fields[0].$formkit");
    }

    @Test
    void shouldRejectUnknownValidationRule() {
        var visual = validVisual();
        visual.getSpec().getSections().get(0).setFields(List.of(field("text", "title", Map.of("validation", "phone"))));

        assertInvalid(visual, "spec.sections[0].fields[0].validation");
    }

    @Test
    void shouldRejectInvalidValidationArguments() {
        var visual = validVisual();
        visual.getSpec()
                .getSections()
                .get(0)
                .setFields(List.of(field("text", "title", Map.of("validation", "between:1"))));

        assertInvalid(visual, "spec.sections[0].fields[0].validation");
    }

    @Test
    void shouldRejectEmptyValidationRule() {
        var visual = validVisual();
        visual.getSpec()
                .getSections()
                .get(0)
                .setFields(List.of(field("text", "title", Map.of("validation", "required|"))));

        assertInvalid(visual, "spec.sections[0].fields[0].validation");
    }

    @Test
    void shouldRejectFieldVariantNotDeclaredBySection() {
        var visual = validVisual();
        visual.getSpec()
                .getSections()
                .get(0)
                .setFields(List.of(field("text", "title", Map.of("variants", List.of("missing")))));

        assertInvalid(visual, "spec.sections[0].fields[0].variants[0]");
    }

    @Test
    void shouldRejectDuplicateStorageKey() {
        var visual = validVisual();
        var template = validTemplate("single", storage("theme-visual", "index"));
        visual.getSpec().getTemplates().add(template);

        assertInvalid(visual, "spec.templates[1].storage.key");
    }

    @Test
    void shouldRejectInvalidStorageKey() {
        var visual = validVisual();
        visual.getSpec().getTemplates().get(0).setStorage(storage("theme-visual", "index/settings"));

        assertInvalid(visual, "spec.templates[0].storage.key");
    }

    @Test
    void shouldRejectSinglePageStorageWithKey() {
        var visual = validVisual();
        visual.getSpec().getTemplates().get(0).setStorage(storage("single-page", "index"));

        assertInvalid(visual, "spec.templates[0].storage.key");
    }

    @Test
    void shouldRejectUnknownVariantInDefaultSection() {
        var visual = validVisual();
        visual.getSpec()
                .getTemplates()
                .get(0)
                .setDefaultSections(List.of(sectionInstance("hero", "missing", Map.of())));

        assertInvalid(visual, "spec.templates[0].defaultSections[0].variant");
    }

    @Test
    void shouldRejectSectionLimitOverflowInPreset() {
        var visual = validVisual();
        visual.getSpec()
                .getTemplates()
                .get(0)
                .getPresets()
                .get(0)
                .setSections(List.of(
                        sectionInstance("hero", "split", Map.of()), sectionInstance("hero", "centered", Map.of())));

        assertInvalid(visual, "spec.templates[0].presets[0].sections[1]");
    }

    @Test
    void shouldRejectUnknownBlockTypeInPreset() {
        var visual = validVisual();
        var block = new ThemeVisual.BlockInstance();
        block.setType("missing");
        var instance = sectionInstance("hero", "split", Map.of());
        instance.setBlocks(List.of(block));
        visual.getSpec().getTemplates().get(0).getPresets().get(0).setSections(List.of(instance));

        assertInvalid(visual, "spec.templates[0].presets[0].sections[0].blocks[0].type");
    }

    @Test
    void shouldRejectDuplicateFieldNames() {
        var visual = validVisual();
        visual.getSpec()
                .getSections()
                .get(0)
                .setFields(List.of(field("text", "title", Map.of()), field("text", "title", Map.of())));

        assertInvalid(visual, "spec.sections[0].fields[1].name");
    }

    @Test
    void shouldRejectOptionsWithoutValue() {
        var visual = validVisual();
        visual.getSpec()
                .getSections()
                .get(0)
                .setFields(List.of(field("select", "layout", Map.of("options", List.of(Map.of("label", "Left"))))));

        assertInvalid(visual, "spec.sections[0].fields[0].options[0].value");
    }

    @Test
    void shouldRejectDefaultItemsWithId() {
        var visual = validVisual();
        visual.getSpec()
                .getSections()
                .get(0)
                .getBlocks()
                .get(0)
                .setDefaultItems(List.of(Map.of("id", "fixed", "title", "Slide")));

        assertInvalid(visual, "spec.sections[0].blocks[0].defaultItems[0].id");
    }

    private static void assertInvalid(ThemeVisual visual, String expectedPath) {
        assertThatThrownBy(() -> ThemeVisualValidator.validate(visual, THEME_NAME))
                .isInstanceOfSatisfying(
                        ThemeVisualValidationException.class,
                        exception -> org.assertj.core.api.Assertions.assertThat(exception.getPath())
                                .isEqualTo(expectedPath));
    }

    private static ThemeVisual validVisual() {
        var visual = new ThemeVisual();
        var metadata = new Metadata();
        metadata.setName(THEME_NAME);
        visual.setMetadata(metadata);

        var spec = new ThemeVisual.ThemeVisualSpec();
        spec.setSchemaVersion(ThemeVisual.CURRENT_SCHEMA_VERSION);

        var hero = new ThemeVisual.Section();
        hero.setType("hero");
        hero.setLabel("Hero");
        hero.setTemplate("sections/hero");
        hero.setLimit(1);
        hero.setDefaultVariant("split");
        hero.setVariants(List.of(variant("split", "Split"), variant("centered", "Centered")));
        hero.setFields(new ArrayList<>(List.of(
                field("text", "title", Map.of("validation", "required", "group", "Content")),
                field("attachment", "image", Map.of()))));

        var slide = new ThemeVisual.Block();
        slide.setType("slide");
        slide.setLabel("Slide");
        slide.setLimit(2);
        slide.setFields(new ArrayList<>(List.of(field("text", "title", Map.of("validation", "required")))));
        slide.setDefaultItems(List.of(Map.of("title", "Default slide")));
        hero.setBlocks(new ArrayList<>(List.of(slide)));

        var posts = section("posts");
        posts.setLimit(3);
        posts.setFields(new ArrayList<>(List.of(field("number", "count", Map.of("validation", "required")))));

        spec.setSections(new ArrayList<>(List.of(hero, posts)));

        var template = validTemplate("index", storage("theme-visual", "index"));
        template.setDefaultSections(
                new ArrayList<>(List.of(sectionInstance("hero", "split", Map.of("title", "Hello")))));
        var preset = new ThemeVisual.Preset();
        preset.setId("complete");
        preset.setLabel("Complete");
        preset.setSections(new ArrayList<>(List.of(sectionInstance("hero", "centered", Map.of("title", "Preset")))));
        template.setPresets(new ArrayList<>(List.of(preset)));
        spec.setTemplates(new ArrayList<>(List.of(template)));

        visual.setSpec(spec);
        return visual;
    }

    private static ThemeVisual.Template validTemplate(String name, ThemeVisual.Storage storage) {
        var template = new ThemeVisual.Template();
        template.setName(name);
        template.setLabel(name);
        template.setStorage(storage);
        template.setSections(List.of("hero", "posts"));
        return template;
    }

    private static ThemeVisual.Section section(String type) {
        var section = new ThemeVisual.Section();
        section.setType(type);
        section.setLabel(type);
        return section;
    }

    private static ThemeVisual.Storage storage(String type, String key) {
        var storage = new ThemeVisual.Storage();
        storage.setType(type);
        storage.setKey(key);
        return storage;
    }

    private static ThemeVisual.Variant variant(String value, String label) {
        var variant = new ThemeVisual.Variant();
        variant.setValue(value);
        variant.setLabel(label);
        return variant;
    }

    private static ThemeVisual.SectionInstance sectionInstance(
            String type, String variant, Map<String, Object> settings) {
        var instance = new ThemeVisual.SectionInstance();
        instance.setType(type);
        instance.setVariant(variant);
        instance.setSettings(settings);
        return instance;
    }

    private static Map<String, Object> field(
            String formkitType, String name, Map<String, Object> additionalProperties) {
        var field = new LinkedHashMap<String, Object>();
        field.put("$formkit", formkitType);
        field.put("name", name);
        field.put("label", name);
        field.putAll(additionalProperties);
        return field;
    }
}
