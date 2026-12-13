package run.halo.app.theme.visual;

import java.net.URI;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import lombok.experimental.UtilityClass;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;
import run.halo.app.core.extension.ThemeVisual;
import run.halo.app.infra.utils.JacksonUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/** Validates versioned theme visual documents without mutating user data. */
@UtilityClass
public class ThemeVisualDocumentValidator {

    public static final int MAX_DOCUMENT_BYTES = 256 * 1024;

    public static final int MAX_SECTIONS = 200;

    public static final int MAX_BLOCKS = 1000;

    private static final int MAX_ID_LENGTH = 128;

    private static final Pattern EMAIL = Pattern.compile("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");

    private static final Set<String> SAFE_URL_SCHEMES = Set.of("http", "https", "mailto", "tel");

    /**
     * Validate a visual document against a template and its manifest.
     *
     * @param document document tree
     * @param manifest validated manifest
     * @param template template selected by the storage endpoint
     */
    public static void validate(@Nullable JsonNode document, ThemeVisual manifest, ThemeVisual.Template template) {
        if (document == null || !document.isObject()) {
            fail("$", "must be an object");
        }
        var schemaVersion = document.get("schemaVersion");
        if (schemaVersion == null
                || !schemaVersion.isNumber()
                || schemaVersion.asInt() != ThemeVisual.CURRENT_SCHEMA_VERSION) {
            fail("schemaVersion", "must be " + ThemeVisual.CURRENT_SCHEMA_VERSION);
        }
        var templateName = requireText(document.get("template"), "template");
        if (!templateName.equals(template.getName())) {
            fail("template", "must equal '" + template.getName() + "'");
        }

        var sections = document.get("sections");
        if (sections == null || !sections.isArray()) {
            fail("sections", "must be an array");
        }
        if (sections.size() > MAX_SECTIONS) {
            fail("sections", "must contain at most " + MAX_SECTIONS + " sections");
        }

        var sectionsByType = new HashMap<String, ThemeVisual.Section>();
        if (manifest.getSpec().getSections() != null) {
            manifest.getSpec().getSections().stream()
                    .filter(Objects::nonNull)
                    .forEach(section -> sectionsByType.put(section.getType(), section));
        }
        var allowedTypes = template.getSections() == null ? null : new HashSet<>(template.getSections());

        var sectionIds = new HashSet<String>();
        var blockIds = new HashSet<String>();
        var sectionCounts = new HashMap<String, Integer>();
        var blockCount = new int[] {0};
        for (var i = 0; i < sections.size(); i++) {
            validateSection(
                    sections.get(i),
                    "sections[" + i + "]",
                    sectionsByType,
                    allowedTypes,
                    sectionIds,
                    blockIds,
                    sectionCounts,
                    blockCount);
        }
    }

    /**
     * Create the initial document for a template from its declared default sections.
     *
     * @param template visual template
     * @return a document ready to be saved
     */
    public static ObjectNode createInitialDocument(ThemeVisual.Template template) {
        var document = JacksonUtils.MAPPER.createObjectNode();
        document.put("schemaVersion", ThemeVisual.CURRENT_SCHEMA_VERSION);
        document.put("template", template.getName());
        var sections = document.putArray("sections");
        if (template.getDefaultSections() != null) {
            template.getDefaultSections().stream()
                    .filter(Objects::nonNull)
                    .forEach(section -> sections.add(toSectionNode(section)));
        }
        return document;
    }

    /**
     * Resolve the variant that should be used for rendering.
     *
     * @param section section definition
     * @param documentVariant variant stored in the document, may be null
     * @return resolved variant or null when the section has no variants
     */
    @Nullable
    public static String resolveVariant(ThemeVisual.Section section, @Nullable String documentVariant) {
        if (StringUtils.isNotBlank(documentVariant)) {
            return documentVariant;
        }
        if (StringUtils.isNotBlank(section.getDefaultVariant())) {
            return section.getDefaultVariant();
        }
        if (section.getVariants() != null && !section.getVariants().isEmpty()) {
            return section.getVariants().getFirst().getValue();
        }
        return null;
    }

    private static ObjectNode toSectionNode(ThemeVisual.SectionInstance section) {
        var node = JacksonUtils.MAPPER.createObjectNode();
        node.put("id", UUID.randomUUID().toString());
        node.put("type", section.getType());
        if (StringUtils.isNotBlank(section.getVariant())) {
            node.put("variant", section.getVariant());
        }
        if (section.getSettings() != null) {
            node.set("settings", JacksonUtils.MAPPER.valueToTree(section.getSettings()));
        }
        if (section.getBlocks() != null) {
            var blocks = node.putArray("blocks");
            section.getBlocks().stream().filter(Objects::nonNull).forEach(block -> blocks.add(toBlockNode(block)));
        }
        return node;
    }

    private static ObjectNode toBlockNode(ThemeVisual.BlockInstance block) {
        var node = JacksonUtils.MAPPER.createObjectNode();
        node.put("id", UUID.randomUUID().toString());
        node.put("type", block.getType());
        if (block.getSettings() != null) {
            node.set("settings", JacksonUtils.MAPPER.valueToTree(block.getSettings()));
        }
        return node;
    }

    private static void validateSection(
            JsonNode sectionNode,
            String path,
            Map<String, ThemeVisual.Section> sectionsByType,
            @Nullable Set<String> allowedTypes,
            Set<String> sectionIds,
            Set<String> blockIds,
            Map<String, Integer> sectionCounts,
            int[] blockCount) {
        if (sectionNode == null || !sectionNode.isObject()) {
            fail(path, "must be an object");
        }
        validateId(sectionNode.get("id"), path + ".id", sectionIds);
        var type = requireText(sectionNode.get("type"), path + ".type");
        var hidden = sectionNode.get("hidden");
        if (hidden != null && !hidden.isNull() && !hidden.isBoolean()) {
            fail(path + ".hidden", "must be a boolean");
        }
        var settings = objectOrEmpty(sectionNode.get("settings"), path + ".settings");
        var blocks = arrayOrEmpty(sectionNode.get("blocks"), path + ".blocks");
        blockCount[0] += blocks.size();
        if (blockCount[0] > MAX_BLOCKS) {
            fail(path + ".blocks", "must contain at most " + MAX_BLOCKS + " blocks per document");
        }

        var definition = sectionsByType.get(type);
        if (definition == null) {
            validateUnknownBlocks(blocks, path + ".blocks", blockIds);
            return;
        }
        if (allowedTypes != null && !allowedTypes.contains(type)) {
            fail(path + ".type", "is not allowed by template.sections");
        }

        var count = sectionCounts.merge(type, 1, Integer::sum);
        if (definition.getLimit() != null && count > definition.getLimit()) {
            fail(path + ".type", "exceeds the section limit " + definition.getLimit());
        }

        var variant = validateVariant(sectionNode.get("variant"), path + ".variant", definition);
        var effectiveSettings = resolveSettings(definition.getFields(), settings);
        validateFields(definition.getFields(), effectiveSettings, variant, path + ".settings");
        validateBlocks(blocks, path + ".blocks", definition, variant, blockIds);
    }

    private static void validateUnknownBlocks(ArrayNode blocks, String path, Set<String> blockIds) {
        for (var i = 0; i < blocks.size(); i++) {
            var block = blocks.get(i);
            var blockPath = path + "[" + i + "]";
            if (block == null || !block.isObject()) {
                fail(blockPath, "must be an object");
            }
            validateId(block.get("id"), blockPath + ".id", blockIds);
            requireText(block.get("type"), blockPath + ".type");
            objectOrEmpty(block.get("settings"), blockPath + ".settings");
        }
    }

    private static void validateBlocks(
            ArrayNode blocks,
            String path,
            ThemeVisual.Section section,
            @Nullable String variant,
            Set<String> blockIds) {
        var blocksByType = new HashMap<String, ThemeVisual.Block>();
        if (section.getBlocks() != null) {
            section.getBlocks().stream()
                    .filter(Objects::nonNull)
                    .forEach(block -> blocksByType.put(block.getType(), block));
        }
        var counts = new HashMap<String, Integer>();
        for (var i = 0; i < blocks.size(); i++) {
            var block = blocks.get(i);
            var blockPath = path + "[" + i + "]";
            if (block == null || !block.isObject()) {
                fail(blockPath, "must be an object");
            }
            validateId(block.get("id"), blockPath + ".id", blockIds);
            var type = requireText(block.get("type"), blockPath + ".type");
            var settings = objectOrEmpty(block.get("settings"), blockPath + ".settings");
            var definition = blocksByType.get(type);
            if (definition == null) {
                continue;
            }
            var count = counts.merge(type, 1, Integer::sum);
            if (definition.getLimit() != null && count > definition.getLimit()) {
                fail(blockPath + ".type", "exceeds the block limit " + definition.getLimit());
            }
            validateFields(
                    definition.getFields(),
                    resolveSettings(definition.getFields(), settings),
                    variant,
                    blockPath + ".settings");
        }
    }

    @Nullable
    private static String validateVariant(@Nullable JsonNode variantNode, String path, ThemeVisual.Section section) {
        if (variantNode == null || variantNode.isNull()) {
            return resolveVariant(section, null);
        }
        if (!variantNode.isString() || StringUtils.isBlank(variantNode.asString())) {
            fail(path, "must be a non-blank string");
        }
        var variant = variantNode.asString();
        var declared = section.getVariants() != null
                && section.getVariants().stream()
                        .filter(Objects::nonNull)
                        .anyMatch(candidate -> variant.equals(candidate.getValue()));
        if (!declared) {
            fail(path, "references unknown variant '" + variant + "'");
        }
        return variant;
    }

    /**
     * Merge manifest field defaults into a settings object.
     *
     * @param fields manifest fields
     * @param settings stored settings, may be null
     * @return effective settings
     */
    public static ObjectNode resolveSettings(@Nullable List<?> fields, @Nullable JsonNode settings) {
        var effective = settings instanceof ObjectNode objectNode
                ? objectNode.deepCopy()
                : JacksonUtils.MAPPER.createObjectNode();
        if (fields == null) {
            return effective;
        }
        for (var item : fields) {
            if (item instanceof Map<?, ?> field) {
                var name = field.get("name");
                if (name instanceof String fieldName && !effective.has(fieldName)) {
                    if (field.containsKey("value")) {
                        effective.set(fieldName, JacksonUtils.MAPPER.valueToTree(field.get("value")));
                    } else {
                        effective.putNull(fieldName);
                    }
                }
            }
        }
        return effective;
    }

    private static void validateFields(
            @Nullable List<?> fields, ObjectNode settings, @Nullable String variant, String path) {
        if (fields == null) {
            return;
        }
        for (var item : fields) {
            if (item instanceof Map<?, ?> field && isApplicable(field, variant)) {
                var name = (String) field.get("name");
                var value = settings.get(name);
                validateField(field, value, path + "." + name);
            }
        }
    }

    private static boolean isApplicable(Map<?, ?> field, @Nullable String variant) {
        if (!field.containsKey("variants")) {
            return true;
        }
        if (!(field.get("variants") instanceof List<?> variants)) {
            return true;
        }
        return variant != null && variants.contains(variant);
    }

    private static void validateField(Map<?, ?> field, @Nullable JsonNode value, String path) {
        var type = (String) field.get("$formkit");
        var rules = validationRules(field.get("validation"));
        if (rules.contains("required") && isEmptyValue(value)) {
            fail(path, "is required");
        }
        if (value == null || value.isNull()) {
            return;
        }

        switch (type) {
            case "text", "textarea", "color" -> requireString(value, path);
            case "email" -> {
                var email = requireString(value, path);
                if (StringUtils.isNotBlank(email) && !EMAIL.matcher(email).matches()) {
                    fail(path, "must be a valid email address");
                }
            }
            case "url" -> validateSafeUrl(requireString(value, path), path);
            case "attachment" -> validateSafeUrl(requireString(value, path), path);
            case "number" -> requireNumber(value, path);
            case "switch" -> {
                if (!value.isBoolean()) {
                    fail(path, "must be a boolean");
                }
            }
            case "checkbox" -> {
                if (!value.isBoolean() && !value.isArray()) {
                    fail(path, "must be a boolean or an array");
                }
            }
            case "select", "radio" -> validateOption(field, value, path);
            default -> {
                // Unknown input types are rejected while loading the manifest.
            }
        }

        validateRules(rules, value, path);
    }

    private static void validateRules(Set<String> rules, JsonNode value, String path) {
        for (var rule : rules) {
            var separator = rule.indexOf(':');
            var name = separator < 0 ? rule : rule.substring(0, separator);
            var rawArguments = separator < 0 ? "" : rule.substring(separator + 1);
            var arguments = parseArguments(rawArguments);
            switch (name) {
                case "required" -> {
                    // Handled before type checks.
                }
                case "email" -> {
                    var text = requireString(value, path);
                    if (StringUtils.isNotBlank(text) && !EMAIL.matcher(text).matches()) {
                        fail(path, "must be a valid email address");
                    }
                }
                case "url" -> validateSafeUrl(requireString(value, path), path);
                case "number" -> requireNumber(value, path);
                case "integer" -> {
                    requireNumber(value, path);
                    if (value.asDouble() != Math.rint(value.asDouble())) {
                        fail(path, "must be an integer");
                    }
                }
                case "length" -> validateLength(value, arguments, path);
                case "min" -> validateMinimum(value, arguments.getFirst(), path);
                case "max" -> validateMaximum(value, arguments.getFirst(), path);
                case "between" -> {
                    if (arguments.size() != 2) {
                        fail(path, "has an invalid between constraint");
                    }
                    validateMinimum(value, arguments.get(0), path);
                    validateMaximum(value, arguments.get(1), path);
                }
                default -> fail(path, "uses unsupported validation rule '" + name + "'");
            }
        }
    }

    private static List<Integer> parseArguments(String rawArguments) {
        if (StringUtils.isBlank(rawArguments)) {
            return List.of();
        }
        var arguments = new ArrayList<Integer>();
        for (var argument : rawArguments.split(",")) {
            arguments.add(Integer.parseInt(argument.trim()));
        }
        return arguments;
    }

    private static void validateLength(JsonNode value, List<Integer> arguments, String path) {
        var length = lengthOf(value, path);
        if (arguments.size() == 1 && length != arguments.getFirst()) {
            fail(path, "must have length " + arguments.getFirst());
        }
        if (arguments.size() == 2 && (length < arguments.get(0) || length > arguments.get(1))) {
            fail(path, "length must be between " + arguments.get(0) + " and " + arguments.get(1));
        }
    }

    private static void validateMinimum(JsonNode value, int minimum, String path) {
        if (value.isNumber()) {
            if (value.asDouble() < minimum) {
                fail(path, "must be at least " + minimum);
            }
            return;
        }
        if (lengthOf(value, path) < minimum) {
            fail(path, "must have at least " + minimum + " items");
        }
    }

    private static void validateMaximum(JsonNode value, int maximum, String path) {
        if (value.isNumber()) {
            if (value.asDouble() > maximum) {
                fail(path, "must be at most " + maximum);
            }
            return;
        }
        if (lengthOf(value, path) > maximum) {
            fail(path, "must have at most " + maximum + " items");
        }
    }

    private static int lengthOf(JsonNode value, String path) {
        if (value.isString()) {
            return value.asString().length();
        }
        if (value.isArray()) {
            return value.size();
        }
        fail(path, "does not support a length constraint");
        return 0;
    }

    private static void validateOption(Map<?, ?> field, JsonNode value, String path) {
        if (!value.isValueNode()) {
            fail(path, "must be a scalar value");
        }
        if (!(field.get("options") instanceof List<?> options)) {
            fail(path, "has no declared options");
            return;
        }
        if (options.isEmpty()) {
            fail(path, "has no declared options");
            return;
        }
        for (var option : options) {
            if (option instanceof Map<?, ?> optionMap
                    && Objects.equals(JacksonUtils.MAPPER.valueToTree(optionMap.get("value")), value)) {
                return;
            }
        }
        fail(path, "must match one of the declared options");
    }

    private static Set<String> validationRules(@Nullable Object validation) {
        var rules = new HashSet<String>();
        if (validation instanceof String expression) {
            addValidationRules(rules, expression);
        } else if (validation instanceof List<?> expressions) {
            expressions.stream()
                    .filter(String.class::isInstance)
                    .map(String.class::cast)
                    .forEach(expression -> addValidationRules(rules, expression));
        }
        return rules;
    }

    private static void addValidationRules(Set<String> rules, String expression) {
        for (var rule : expression.split("\\|")) {
            if (StringUtils.isNotBlank(rule)) {
                rules.add(rule.trim());
            }
        }
    }

    private static boolean isEmptyValue(@Nullable JsonNode value) {
        if (value == null || value.isNull()) {
            return true;
        }
        if (value.isString()) {
            return StringUtils.isBlank(value.asString());
        }
        if (value.isArray()) {
            return value.isEmpty();
        }
        return false;
    }

    private static String requireString(JsonNode value, String path) {
        if (!value.isString()) {
            fail(path, "must be a string");
        }
        return value.asString();
    }

    private static void requireNumber(JsonNode value, String path) {
        if (!value.isNumber()) {
            fail(path, "must be a number");
        }
    }

    private static void validateSafeUrl(String value, String path) {
        if (StringUtils.isBlank(value)) {
            return;
        }
        if (value.startsWith("//")) {
            fail(path, "must not be a protocol-relative URL");
        }
        if (value.startsWith("/")) {
            return;
        }
        try {
            var uri = URI.create(value);
            var scheme = uri.getScheme();
            if (scheme == null || !SAFE_URL_SCHEMES.contains(scheme.toLowerCase())) {
                fail(path, "must use http, https, mailto, tel, or a site-relative path");
            }
        } catch (IllegalArgumentException e) {
            fail(path, "must be a valid URL");
        }
    }

    private static ObjectNode objectOrEmpty(@Nullable JsonNode node, String path) {
        if (node == null) {
            return JacksonUtils.MAPPER.createObjectNode();
        }
        if (!node.isObject()) {
            fail(path, "must be an object");
        }
        return (ObjectNode) node;
    }

    private static ArrayNode arrayOrEmpty(@Nullable JsonNode node, String path) {
        if (node == null) {
            return JacksonUtils.MAPPER.createArrayNode();
        }
        if (!node.isArray()) {
            fail(path, "must be an array");
        }
        return (ArrayNode) node;
    }

    private static void validateId(@Nullable JsonNode idNode, String path, Set<String> ids) {
        var id = requireText(idNode, path);
        if (id.length() > MAX_ID_LENGTH) {
            fail(path, "must contain at most " + MAX_ID_LENGTH + " characters");
        }
        if (!ids.add(id)) {
            fail(path, "must be unique within the document");
        }
    }

    private static String requireText(@Nullable JsonNode node, String path) {
        if (node == null || !node.isString() || StringUtils.isBlank(node.asString())) {
            fail(path, "must be a non-blank string");
        }
        return node.asString();
    }

    private static void fail(String path, String message) {
        throw new ThemeVisualDocumentValidationException(path, message);
    }
}
