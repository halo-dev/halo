package run.halo.app.theme.visual;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;
import run.halo.app.core.extension.ThemeVisual;
import run.halo.app.core.extension.ThemeVisual.Storage;

/** Validates a {@link ThemeVisual} manifest before it is persisted or used by the Console editor. */
@UtilityClass
public class ThemeVisualValidator {

    private static final Pattern FIELD_NAME = Pattern.compile("[A-Za-z][A-Za-z0-9_-]*");

    private static final Pattern CONFIG_MAP_KEY = Pattern.compile("[-._a-zA-Z0-9]+");

    private static final int CONFIG_MAP_KEY_MAX_LENGTH = 253;

    private static final Set<String> ALLOWED_FORMKIT_TYPES = Set.of(
            "text",
            "textarea",
            "number",
            "select",
            "radio",
            "checkbox",
            "switch",
            "email",
            "url",
            "attachment",
            "color");

    private static final Set<String> ALLOWED_VALIDATION_RULES =
            Set.of("required", "email", "url", "number", "integer", "length", "min", "max", "between");

    private static final Set<String> RULES_WITH_ARGUMENTS = Set.of("length", "min", "max", "between");

    private static final Set<String> FORBIDDEN_FIELD_KEYS = Set.of("type", "default", "required");

    private static final String MUST_NOT_BE_BLANK = "must not be blank";

    private static final String NAME_SUFFIX = ".name";

    /**
     * Validate a visual manifest for the given theme.
     *
     * @param visual the manifest to validate
     * @param themeName the theme name from the enclosing theme manifest
     * @throws ThemeVisualValidationException when the manifest is invalid
     */
    public static void validate(@Nullable ThemeVisual visual, @Nullable String themeName) {
        if (visual == null) {
            fail("visual", "must not be null");
        }
        if (StringUtils.isBlank(themeName)) {
            fail("themeName", MUST_NOT_BE_BLANK);
        }

        var metadata = visual.getMetadata();
        if (metadata == null) {
            fail("metadata", "must not be null");
        }
        var name = metadata.getName();
        if (StringUtils.isBlank(name)) {
            fail("metadata.name", MUST_NOT_BE_BLANK);
        }
        if (!themeName.equals(name)) {
            fail("metadata.name", "must match theme name '" + themeName + "'");
        }

        var spec = visual.getSpec();
        if (spec == null) {
            fail("spec", "must not be null");
        }
        if (!Objects.equals(spec.getSchemaVersion(), ThemeVisual.CURRENT_SCHEMA_VERSION)) {
            fail("spec.schemaVersion", "must be " + ThemeVisual.CURRENT_SCHEMA_VERSION);
        }

        var sections = validateSections(spec.getSections());
        validateTemplates(spec.getTemplates(), sections);
        if (ThemeVisualStorage.usesThemeVisualStorage(visual) && !ThemeVisualStorage.isValidConfigMapName(themeName)) {
            fail(
                    "spec.templates[].storage",
                    "cannot derive a valid visual ConfigMap name from theme name '" + themeName + "'");
        }
    }

    private static Map<String, ThemeVisual.Section> validateSections(@Nullable List<ThemeVisual.Section> sections) {
        var sectionsByType = new LinkedHashMap<String, ThemeVisual.Section>();
        var list = safeList(sections);
        for (var i = 0; i < list.size(); i++) {
            var section = list.get(i);
            var path = "spec.sections[" + i + "]";
            if (section == null) {
                fail(path, "must not be null");
            }
            var type = requireText(section.getType(), path + ".type", MUST_NOT_BE_BLANK);
            if (sectionsByType.putIfAbsent(type, section) != null) {
                fail(path + ".type", "duplicates section type '" + type + "'");
            }
            requireText(section.getLabel(), path + ".label", MUST_NOT_BE_BLANK);
            if (section.getTemplate() != null) {
                validateTemplatePath(section.getTemplate(), path + ".template");
            }
            validateLimit(section.getLimit(), path + ".limit");

            var variantValues = validateVariants(section.getVariants(), section.getDefaultVariant(), path);
            validateFields(section.getFields(), path + ".fields", variantValues);
            validateBlocks(section.getBlocks(), path + ".blocks", variantValues);
        }
        return sectionsByType;
    }

    private static void validateTemplates(
            @Nullable List<ThemeVisual.Template> templates, Map<String, ThemeVisual.Section> sectionsByType) {
        var list = safeList(templates);
        if (list.isEmpty()) {
            fail("spec.templates", "must contain at least one template");
        }

        var templateNames = new HashSet<String>();
        var storageKeys = new HashSet<String>();
        for (var i = 0; i < list.size(); i++) {
            var template = list.get(i);
            var path = "spec.templates[" + i + "]";
            if (template == null) {
                fail(path, "must not be null");
            }
            var name = requireText(template.getName(), path + NAME_SUFFIX, MUST_NOT_BE_BLANK);
            if (!templateNames.add(name)) {
                fail(path + NAME_SUFFIX, "duplicates template name '" + name + "'");
            }
            requireText(template.getLabel(), path + ".label", MUST_NOT_BE_BLANK);
            validateStorage(template.getStorage(), path + ".storage", storageKeys);

            var allowedSectionTypes = validateAllowedSections(template.getSections(), sectionsByType, path);
            validateSectionInstances(
                    template.getDefaultSections(), path + ".defaultSections", sectionsByType, allowedSectionTypes);

            var presetIds = new HashSet<String>();
            var presets = safeList(template.getPresets());
            for (var j = 0; j < presets.size(); j++) {
                var preset = presets.get(j);
                var presetPath = path + ".presets[" + j + "]";
                if (preset == null) {
                    fail(presetPath, "must not be null");
                }
                var presetId = requireText(preset.getId(), presetPath + ".id", MUST_NOT_BE_BLANK);
                if (!presetIds.add(presetId)) {
                    fail(presetPath + ".id", "duplicates preset id '" + presetId + "'");
                }
                requireText(preset.getLabel(), presetPath + ".label", MUST_NOT_BE_BLANK);
                if (preset.getSections() == null) {
                    fail(presetPath + ".sections", "must not be null");
                }
                validateSectionInstances(
                        preset.getSections(), presetPath + ".sections", sectionsByType, allowedSectionTypes);
            }
        }
    }

    @Nullable
    private static Set<String> validateAllowedSections(
            @Nullable List<String> sectionTypes, Map<String, ThemeVisual.Section> sectionsByType, String templatePath) {
        if (sectionTypes == null) {
            return null;
        }
        var allowed = new LinkedHashSet<String>();
        for (var i = 0; i < sectionTypes.size(); i++) {
            var path = templatePath + ".sections[" + i + "]";
            var sectionType = requireText(sectionTypes.get(i), path, MUST_NOT_BE_BLANK);
            if (!sectionsByType.containsKey(sectionType)) {
                fail(path, "references unknown section type '" + sectionType + "'");
            }
            if (!allowed.add(sectionType)) {
                fail(path, "duplicates section type '" + sectionType + "'");
            }
        }
        return allowed;
    }

    private static void validateStorage(@Nullable Storage storage, String path, Set<String> storageKeys) {
        if (storage == null) {
            fail(path, "must not be null");
        }
        var type = requireText(storage.getType(), path + ".type", MUST_NOT_BE_BLANK);
        switch (type) {
            case ThemeVisual.STORAGE_TYPE_THEME_VISUAL -> {
                var key = requireText(storage.getKey(), path + ".key", MUST_NOT_BE_BLANK);
                if (key.length() > CONFIG_MAP_KEY_MAX_LENGTH
                        || !CONFIG_MAP_KEY.matcher(key).matches()) {
                    fail(path + ".key", "must be a valid ConfigMap key");
                }
                if (!storageKeys.add(key)) {
                    fail(path + ".key", "duplicates storage key '" + key + "'");
                }
            }
            case ThemeVisual.STORAGE_TYPE_SINGLE_PAGE -> {
                if (StringUtils.isNotBlank(storage.getKey())) {
                    fail(path + ".key", "must not be set for single-page storage");
                }
            }
            default -> fail(path + ".type", "must be one of 'theme-visual' or 'single-page'");
        }
    }

    private static Set<String> validateVariants(
            @Nullable List<ThemeVisual.Variant> variants, @Nullable String defaultVariant, String sectionPath) {
        var values = new LinkedHashSet<String>();
        var list = safeList(variants);
        for (var i = 0; i < list.size(); i++) {
            var variant = list.get(i);
            var path = sectionPath + ".variants[" + i + "]";
            if (variant == null) {
                fail(path, "must not be null");
            }
            var value = requireText(variant.getValue(), path + ".value", MUST_NOT_BE_BLANK);
            requireText(variant.getLabel(), path + ".label", MUST_NOT_BE_BLANK);
            if (!values.add(value)) {
                fail(path + ".value", "duplicates variant value '" + value + "'");
            }
        }
        if (StringUtils.isNotBlank(defaultVariant) && !values.contains(defaultVariant)) {
            fail(sectionPath + ".defaultVariant", "must reference a declared variant");
        }
        return values;
    }

    private static void validateBlocks(
            @Nullable List<ThemeVisual.Block> blocks, String path, Set<String> sectionVariantValues) {
        var blockTypes = new HashSet<String>();
        var list = safeList(blocks);
        for (var i = 0; i < list.size(); i++) {
            var block = list.get(i);
            var blockPath = path + "[" + i + "]";
            if (block == null) {
                fail(blockPath, "must not be null");
            }
            var type = requireText(block.getType(), blockPath + ".type", MUST_NOT_BE_BLANK);
            if (!blockTypes.add(type)) {
                fail(blockPath + ".type", "duplicates block type '" + type + "'");
            }
            requireText(block.getLabel(), blockPath + ".label", MUST_NOT_BE_BLANK);
            validateLimit(block.getLimit(), blockPath + ".limit");
            validateFields(block.getFields(), blockPath + ".fields", sectionVariantValues);
            validateDefaultItems(block.getDefaultItems(), block.getLimit(), blockPath + ".defaultItems");
        }
    }

    private static void validateDefaultItems(@Nullable List<?> defaultItems, @Nullable Integer limit, String path) {
        var items = safeList(defaultItems);
        if (limit != null && items.size() > limit) {
            fail(path, "contains more items than the block limit " + limit);
        }
        for (var i = 0; i < items.size(); i++) {
            var item = items.get(i);
            if (item == null) {
                fail(path + "[" + i + "]", "must not be null");
            }
            if (!(item instanceof Map<?, ?> itemMap)) {
                fail(path + "[" + i + "]", "must be an object");
                continue;
            }
            if (itemMap.containsKey("id")) {
                fail(path + "[" + i + "].id", "must not be declared in defaultItems");
            }
        }
    }

    private static void validateFields(@Nullable List<?> fields, String path, Set<String> sectionVariantValues) {
        var fieldNames = new HashSet<String>();
        var list = safeList(fields);
        for (var i = 0; i < list.size(); i++) {
            var field = list.get(i);
            var fieldPath = path + "[" + i + "]";
            if (field == null) {
                fail(fieldPath, "must not be null");
            }
            if (!(field instanceof Map<?, ?> fieldMap)) {
                fail(fieldPath, "must be an object");
                continue;
            }
            validateField(fieldMap, fieldPath, fieldNames, sectionVariantValues);
        }
    }

    private static void validateField(
            Map<?, ?> field, String path, Set<String> fieldNames, Set<String> sectionVariantValues) {
        if (field.containsKey("$el")) {
            fail(path + ".$el", "is not supported");
        }
        var formkit = field.get("$formkit");
        if (!(formkit instanceof String formkitType) || !ALLOWED_FORMKIT_TYPES.contains(formkitType)) {
            fail(path + ".$formkit", "must be a supported FormKit input type");
        }
        for (var forbiddenKey : FORBIDDEN_FIELD_KEYS) {
            if (field.containsKey(forbiddenKey)) {
                fail(path + "." + forbiddenKey, "is not a valid FormKit manifest field");
            }
        }
        var name = requireText(field.get("name"), path + NAME_SUFFIX, MUST_NOT_BE_BLANK);
        if (!FIELD_NAME.matcher(name).matches()) {
            fail(path + NAME_SUFFIX, "must match [A-Za-z][A-Za-z0-9_-]*");
        }
        if (!fieldNames.add(name)) {
            fail(path + NAME_SUFFIX, "duplicates field name '" + name + "'");
        }
        validateValidation(field.get("validation"), path + ".validation");
        validateOptions(field.get("options"), path + ".options");
        validateFieldMetadata(field, path, sectionVariantValues);
    }

    private static void validateFieldMetadata(Map<?, ?> field, String path, Set<String> sectionVariantValues) {
        if (field.containsKey("group")) {
            requireText(field.get("group"), path + ".group", MUST_NOT_BE_BLANK);
        }
        if (!field.containsKey("variants")) {
            return;
        }
        var variants = field.get("variants");
        if (!(variants instanceof List<?>)) {
            fail(path + ".variants", "must be a list");
        }
        var variantList = (List<?>) variants;
        for (var i = 0; i < variantList.size(); i++) {
            var variant = requireText(variantList.get(i), path + ".variants[" + i + "]", MUST_NOT_BE_BLANK);
            if (!sectionVariantValues.contains(variant)) {
                fail(path + ".variants[" + i + "]", "references unknown section variant '" + variant + "'");
            }
        }
    }

    private static void validateValidation(@Nullable Object validation, String path) {
        if (validation == null) {
            return;
        }
        if (validation instanceof String expression) {
            validateValidationExpression(expression, path);
            return;
        }
        if (!(validation instanceof List<?>)) {
            fail(path, "must be a string or a list of strings");
        }
        var ruleList = (List<?>) validation;
        for (var i = 0; i < ruleList.size(); i++) {
            var rule = requireText(ruleList.get(i), path + "[" + i + "]", MUST_NOT_BE_BLANK);
            validateValidationExpression(rule, path + "[" + i + "]");
        }
    }

    private static void validateValidationExpression(String expression, String path) {
        var rules = expression.split("\\|", -1);
        for (var ruleExpression : rules) {
            var rule = ruleExpression.trim();
            if (rule.isEmpty()) {
                fail(path, "must not contain an empty validation rule");
            }
            var separator = rule.indexOf(':');
            var ruleName = separator < 0 ? rule : rule.substring(0, separator);
            var arguments = separator < 0 ? "" : rule.substring(separator + 1);
            if (!ALLOWED_VALIDATION_RULES.contains(ruleName)) {
                fail(path, "uses unsupported validation rule '" + ruleName + "'");
            }
            if (!arguments.isBlank() && !RULES_WITH_ARGUMENTS.contains(ruleName)) {
                fail(path, "validation rule '" + ruleName + "' does not accept arguments");
            }
            if (!arguments.isBlank()) {
                validateRuleArguments(ruleName, arguments, path);
            }
        }
    }

    private static void validateRuleArguments(String ruleName, String arguments, String path) {
        var values = arguments.split(",", -1);
        var expectedCount =
                switch (ruleName) {
                    case "length" -> values.length == 1 || values.length == 2 ? values.length : -1;
                    case "between" -> values.length == 2 ? 2 : -1;
                    default -> values.length == 1 ? 1 : -1;
                };
        if (expectedCount < 0) {
            fail(path, "validation rule '" + ruleName + "' has an invalid argument count");
        }
        for (var value : values) {
            try {
                if (Integer.parseInt(value.trim()) < 0) {
                    fail(path, "validation rule '" + ruleName + "' requires non-negative integers");
                }
            } catch (NumberFormatException e) {
                fail(path, "validation rule '" + ruleName + "' requires integer arguments");
            }
        }
    }

    private static void validateOptions(@Nullable Object options, String path) {
        if (options == null) {
            return;
        }
        if (!(options instanceof List<?>)) {
            fail(path, "must be a list");
        }
        var optionList = (List<?>) options;
        var values = new HashSet<Object>();
        for (var i = 0; i < optionList.size(); i++) {
            var optionPath = path + "[" + i + "]";
            var option = optionList.get(i);
            if (!(option instanceof Map<?, ?>)) {
                fail(optionPath, "must be an object with label and value");
            }
            var optionMap = (Map<?, ?>) option;
            requireText(optionMap.get("label"), optionPath + ".label", MUST_NOT_BE_BLANK);
            if (!optionMap.containsKey("value")) {
                fail(optionPath + ".value", "must not be null");
            }
            var value = optionMap.get("value");
            if (value == null || value instanceof Map<?, ?> || value instanceof List<?>) {
                fail(optionPath + ".value", "must be a scalar value");
            }
            if (!values.add(value)) {
                fail(optionPath + ".value", "duplicates option value '" + value + "'");
            }
        }
    }

    private static void validateSectionInstances(
            @Nullable List<ThemeVisual.SectionInstance> instances,
            String path,
            Map<String, ThemeVisual.Section> sectionsByType,
            @Nullable Set<String> allowedSectionTypes) {
        var counts = new HashMap<String, Integer>();
        var list = safeList(instances);
        for (var i = 0; i < list.size(); i++) {
            var instance = list.get(i);
            var instancePath = path + "[" + i + "]";
            if (instance == null) {
                fail(instancePath, "must not be null");
            }
            var type = requireText(instance.getType(), instancePath + ".type", MUST_NOT_BE_BLANK);
            var section = sectionsByType.get(type);
            if (section == null) {
                fail(instancePath + ".type", "references unknown section type '" + type + "'");
            }
            if (allowedSectionTypes != null && !allowedSectionTypes.contains(type)) {
                fail(instancePath + ".type", "is not allowed by template.sections");
            }
            var count = counts.merge(type, 1, Integer::sum);
            if (section.getLimit() != null && count > section.getLimit()) {
                fail(instancePath, "exceeds the section limit " + section.getLimit());
            }
            if (instance.getVariant() != null) {
                if (StringUtils.isBlank(instance.getVariant())) {
                    fail(instancePath + ".variant", MUST_NOT_BE_BLANK);
                }
                if (!hasVariant(section, instance.getVariant())) {
                    fail(instancePath + ".variant", "references unknown variant '" + instance.getVariant() + "'");
                }
            }
            validateBlockInstances(instance.getBlocks(), instancePath + ".blocks", section);
        }
    }

    private static void validateBlockInstances(
            @Nullable List<ThemeVisual.BlockInstance> instances, String path, ThemeVisual.Section section) {
        var counts = new HashMap<String, Integer>();
        var blocksByType = new HashMap<String, ThemeVisual.Block>();
        safeList(section.getBlocks()).forEach(block -> {
            if (block != null && StringUtils.isNotBlank(block.getType())) {
                blocksByType.putIfAbsent(block.getType(), block);
            }
        });

        var list = safeList(instances);
        for (var i = 0; i < list.size(); i++) {
            var instance = list.get(i);
            var instancePath = path + "[" + i + "]";
            if (instance == null) {
                fail(instancePath, "must not be null");
            }
            var type = requireText(instance.getType(), instancePath + ".type", MUST_NOT_BE_BLANK);
            var block = blocksByType.get(type);
            if (block == null) {
                fail(instancePath + ".type", "references unknown block type '" + type + "'");
            }
            var count = counts.merge(type, 1, Integer::sum);
            if (block.getLimit() != null && count > block.getLimit()) {
                fail(instancePath, "exceeds the block limit " + block.getLimit());
            }
        }
    }

    private static boolean hasVariant(ThemeVisual.Section section, String variant) {
        return safeList(section.getVariants()).stream()
                .filter(Objects::nonNull)
                .anyMatch(candidate -> variant.equals(candidate.getValue()));
    }

    private static void validateLimit(@Nullable Integer limit, String path) {
        if (limit != null && limit <= 0) {
            fail(path, "must be a positive integer");
        }
    }

    private static void validateTemplatePath(String template, String path) {
        if (StringUtils.isBlank(template)) {
            fail(path, MUST_NOT_BE_BLANK);
        }
        if (template.startsWith("/") || template.contains("..") || template.contains("\\") || template.contains(":")) {
            fail(path, "must be a safe theme-relative path");
        }
    }

    private static String requireText(@Nullable Object value, String path, String message) {
        if (!(value instanceof String text) || StringUtils.isBlank(text)) {
            fail(path, message);
        }
        return (String) value;
    }

    private static <T> List<T> safeList(@Nullable List<T> list) {
        return list == null ? List.of() : list;
    }

    private static void fail(String path, String message) {
        throw new ThemeVisualValidationException(path, message);
    }
}
