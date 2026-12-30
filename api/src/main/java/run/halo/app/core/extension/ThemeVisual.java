package run.halo.app.core.extension;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.Map;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.ToString;
import run.halo.app.extension.AbstractExtension;
import run.halo.app.extension.GVK;
import run.halo.app.extension.GroupVersionKind;

/**
 * Theme visual configuration manifest.
 *
 * <p>A theme may ship one {@code visual.yaml} file. The manifest declares the pages, sections, blocks, FormKit fields,
 * variants, and presets that the Console visual editor can use. It does not contain user document data.
 *
 * @since 2.28.0
 */
@Data
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = true)
@GVK(
        group = "theme.halo.run",
        version = "v1alpha1",
        kind = ThemeVisual.KIND,
        plural = "themevisuals",
        singular = "themevisual")
public class ThemeVisual extends AbstractExtension {

    public static final String KIND = "ThemeVisual";

    public static final GroupVersionKind GVK = GroupVersionKind.fromExtension(ThemeVisual.class);

    public static final int CURRENT_SCHEMA_VERSION = 1;

    public static final String STORAGE_TYPE_THEME_VISUAL = "theme-visual";

    public static final String STORAGE_TYPE_SINGLE_PAGE = "single-page";

    /** Visual configuration manifest payload. */
    @Schema(requiredMode = REQUIRED)
    private ThemeVisualSpec spec;

    /** Declared visual pages, reusable sections, blocks, fields, variants, and presets. */
    @Data
    public static class ThemeVisualSpec {

        /** Manifest schema version understood by the running Core. */
        @Schema(requiredMode = REQUIRED, defaultValue = "1")
        private Integer schemaVersion;

        /** Reusable section definitions keyed by their stable type. */
        private List<Section> sections;

        /** Page templates exposed by the visual editor. */
        private List<Template> templates;
    }

    /** Reusable section definition. */
    @Data
    public static class Section {

        /** Stable section type referenced by documents and templates. */
        @Schema(requiredMode = REQUIRED, minLength = 1)
        private String type;

        /** Human-readable name shown in the editor. */
        @Schema(requiredMode = REQUIRED, minLength = 1)
        private String label;

        /** Optional description shown in the section picker. */
        private String description;

        /** Theme-relative section template path. */
        private String template;

        /** Maximum number of section instances allowed on one page. */
        private Integer limit;

        /** Variant selected for new section instances. */
        private String defaultVariant;

        /** Variants supported by this section. */
        private List<Variant> variants;

        /** FormKit schema nodes for section settings. */
        private List<Map<String, Object>> fields;

        /** Repeatable child item definitions. */
        private List<Block> blocks;
    }

    /** Section variant declaration. */
    @Data
    public static class Variant {

        /** Stable variant value stored in documents. */
        @Schema(requiredMode = REQUIRED, minLength = 1)
        private String value;

        /** Human-readable variant label. */
        @Schema(requiredMode = REQUIRED, minLength = 1)
        private String label;
    }

    /** Repeatable block definition nested inside a section. */
    @Data
    public static class Block {

        /** Stable block type referenced by documents. */
        @Schema(requiredMode = REQUIRED, minLength = 1)
        private String type;

        /** Human-readable name shown in the editor. */
        @Schema(requiredMode = REQUIRED, minLength = 1)
        private String label;

        /** Maximum number of block instances allowed on one section. */
        private Integer limit;

        /** Default settings maps used when adding a block instance. */
        private List<Map<String, Object>> defaultItems;

        /** FormKit schema nodes for block settings. */
        private List<Map<String, Object>> fields;
    }

    /** Page template exposed by the visual editor. */
    @Data
    public static class Template {

        /** Halo template name, such as {@code index}. */
        @Schema(requiredMode = REQUIRED, minLength = 1)
        private String name;

        /** Human-readable page name. */
        @Schema(requiredMode = REQUIRED, minLength = 1)
        private String label;

        /** Optional public route for singleton pages, such as {@code /}. */
        private String route;

        /** Where the visual document is stored. */
        @Schema(requiredMode = REQUIRED)
        private Storage storage;

        /** Section types allowed on this page; null means all declared sections. */
        private List<String> sections;

        /** Whether the editor allows hiding sections. */
        private Boolean allowSectionVisibility;

        /** Sections used when creating a new document. */
        private List<SectionInstance> defaultSections;

        /** Page-level presets. */
        private List<Preset> presets;
    }

    /** Visual document storage declaration. */
    @Data
    public static class Storage {

        /** Storage type: {@code theme-visual} or {@code single-page}. */
        @Schema(requiredMode = REQUIRED, minLength = 1)
        private String type;

        /** ConfigMap key for {@code theme-visual} storage. */
        private String key;
    }

    /** Section instance template used by defaults and presets. */
    @Data
    public static class SectionInstance {

        /** Section type from the manifest. */
        @Schema(requiredMode = REQUIRED, minLength = 1)
        private String type;

        /** Optional section variant. */
        private String variant;

        /** Section setting values. */
        private Map<String, Object> settings;

        /** Nested block instances. */
        private List<BlockInstance> blocks;
    }

    /** Block instance template used by defaults and presets. */
    @Data
    public static class BlockInstance {

        /** Block type from the owning section definition. */
        @Schema(requiredMode = REQUIRED, minLength = 1)
        private String type;

        /** Block setting values. */
        private Map<String, Object> settings;
    }

    /** Page-level section preset. */
    @Data
    public static class Preset {

        /** Stable preset identifier, unique within the template. */
        @Schema(requiredMode = REQUIRED, minLength = 1)
        private String id;

        /** Human-readable preset label. */
        @Schema(requiredMode = REQUIRED, minLength = 1)
        private String label;

        /** Optional preset description. */
        private String description;

        /** Sections that replace the current page sections. */
        private List<SectionInstance> sections;
    }
}
