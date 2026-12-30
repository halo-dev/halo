package run.halo.app.theme.finders.impl;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;
import org.springframework.web.server.ServerErrorException;
import reactor.core.publisher.Mono;
import run.halo.app.core.extension.ThemeVisual;
import run.halo.app.extension.ConfigMap;
import run.halo.app.extension.ReactiveExtensionClient;
import run.halo.app.infra.SystemConfigFetcher;
import run.halo.app.infra.SystemSetting;
import run.halo.app.infra.utils.JacksonUtils;
import run.halo.app.theme.DefaultTemplateEnum;
import run.halo.app.theme.finders.Finder;
import run.halo.app.theme.finders.ThemeVisualFinder;
import run.halo.app.theme.finders.vo.ThemeVisualBlockVo;
import run.halo.app.theme.finders.vo.ThemeVisualSectionVo;
import run.halo.app.theme.finders.vo.ThemeVisualVo;
import run.halo.app.theme.visual.ThemeVisualDocumentValidator;
import run.halo.app.theme.visual.ThemeVisualStorage;
import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Default implementation of {@link ThemeVisualFinder}.
 *
 * @since 2.28.0
 */
@Finder("themeVisual")
@RequiredArgsConstructor
public class ThemeVisualFinderImpl implements ThemeVisualFinder {

    private static final TypeReference<Map<String, Object>> SETTINGS_TYPE = new TypeReference<>() {};

    private final ReactiveExtensionClient client;

    private final SystemConfigFetcher systemConfigFetcher;

    @Override
    public Mono<ThemeVisualVo> get() {
        return get(DefaultTemplateEnum.INDEX.getValue());
    }

    @Override
    public Mono<ThemeVisualVo> get(String templateName) {
        var resolvedTemplateName = StringUtils.defaultIfBlank(templateName, DefaultTemplateEnum.INDEX.getValue());
        return systemConfigFetcher
                .fetch(SystemSetting.Theme.GROUP, SystemSetting.Theme.class)
                .map(SystemSetting.Theme::getActive)
                .filter(StringUtils::isNotBlank)
                .flatMap(themeName -> load(themeName, resolvedTemplateName))
                .defaultIfEmpty(ThemeVisualVo.empty(resolvedTemplateName));
    }

    @Override
    public Mono<String> getTemplate() {
        return Mono.just(DefaultTemplateEnum.INDEX.getValue());
    }

    @Override
    public Mono<List<ThemeVisualSectionVo>> getSections() {
        return get().map(ThemeVisualVo::getSections);
    }

    private Mono<ThemeVisualVo> load(String themeName, String templateName) {
        return client.fetch(ThemeVisual.class, themeName).flatMap(manifest -> {
            var template =
                    ThemeVisualStorage.findTemplate(manifest, templateName).orElse(null);
            if (template == null
                    || template.getStorage() == null
                    || !ThemeVisual.STORAGE_TYPE_THEME_VISUAL.equals(
                            template.getStorage().getType())
                    || StringUtils.isBlank(template.getStorage().getKey())) {
                return Mono.empty();
            }
            return loadDocument(themeName, template).map(document -> toVo(manifest, templateName, document));
        });
    }

    private Mono<ObjectNode> loadDocument(String themeName, ThemeVisual.Template template) {
        return client.fetch(ConfigMap.class, ThemeVisualStorage.configMapName(themeName))
                .flatMap(configMap -> {
                    var document = readDocument(configMap, template.getStorage().getKey());
                    return document == null ? Mono.empty() : Mono.just(document);
                })
                .switchIfEmpty(Mono.fromSupplier(() -> ThemeVisualDocumentValidator.createInitialDocument(template)));
    }

    private static @Nullable ObjectNode readDocument(ConfigMap configMap, String key) {
        var json = configMap.getData() == null ? null : configMap.getData().get(key);
        if (json == null) {
            return null;
        }
        try {
            var node = JacksonUtils.MAPPER.readTree(json);
            if (node == null || !node.isObject()) {
                throw new ServerErrorException("Stored theme visual document is not a JSON object.", null);
            }
            return (ObjectNode) node;
        } catch (JacksonException e) {
            throw new ServerErrorException("Stored theme visual document is not valid JSON.", e);
        }
    }

    private static ThemeVisualVo toVo(ThemeVisual manifest, String templateName, ObjectNode document) {
        var definitions = new HashMap<String, ThemeVisual.Section>();
        if (manifest.getSpec().getSections() != null) {
            manifest.getSpec().getSections().stream()
                    .filter(Objects::nonNull)
                    .forEach(section -> definitions.put(section.getType(), section));
        }

        var sections = new ArrayList<ThemeVisualSectionVo>();
        var documentSections = document.get("sections");
        if (documentSections == null || !documentSections.isArray()) {
            return ThemeVisualVo.empty(templateName);
        }
        for (var sectionNode : documentSections) {
            if (sectionNode == null || !sectionNode.isObject() || isHidden(sectionNode)) {
                continue;
            }
            var type = textOrNull(sectionNode.get("type"));
            var definition = type == null ? null : definitions.get(type);
            if (definition == null) {
                continue;
            }
            sections.add(ThemeVisualSectionVo.builder()
                    .id(textOrNull(sectionNode.get("id")))
                    .type(type)
                    .variant(resolveVariant(definition, sectionNode))
                    .settings(resolveSettings(definition.getFields(), sectionNode.get("settings")))
                    .blocks(resolveBlocks(definition, sectionNode.get("blocks")))
                    .build());
        }
        return ThemeVisualVo.builder()
                .template(templateName)
                .sections(List.copyOf(sections))
                .build();
    }

    private static boolean isHidden(JsonNode sectionNode) {
        var hidden = sectionNode.get("hidden");
        return hidden != null && hidden.isBoolean() && hidden.asBoolean();
    }

    private static String resolveVariant(ThemeVisual.Section definition, JsonNode sectionNode) {
        var node = sectionNode.get("variant");
        if (node != null && node.isString()) {
            var value = node.asString();
            var declared = definition.getVariants() != null
                    && definition.getVariants().stream()
                            .filter(Objects::nonNull)
                            .anyMatch(variant -> value.equals(variant.getValue()));
            if (declared) {
                return value;
            }
        }
        return ThemeVisualDocumentValidator.resolveVariant(definition, null);
    }

    private static List<ThemeVisualBlockVo> resolveBlocks(ThemeVisual.Section definition, JsonNode blocksNode) {
        if (blocksNode == null || !blocksNode.isArray()) {
            return List.of();
        }
        var definitions = new HashMap<String, ThemeVisual.Block>();
        if (definition.getBlocks() != null) {
            definition.getBlocks().stream()
                    .filter(Objects::nonNull)
                    .forEach(block -> definitions.put(block.getType(), block));
        }

        var blocks = new ArrayList<ThemeVisualBlockVo>();
        for (var blockNode : blocksNode) {
            if (blockNode == null || !blockNode.isObject()) {
                continue;
            }
            var type = textOrNull(blockNode.get("type"));
            var blockDefinition = type == null ? null : definitions.get(type);
            if (blockDefinition == null) {
                continue;
            }
            blocks.add(ThemeVisualBlockVo.builder()
                    .id(textOrNull(blockNode.get("id")))
                    .type(type)
                    .settings(resolveSettings(blockDefinition.getFields(), blockNode.get("settings")))
                    .build());
        }
        return List.copyOf(blocks);
    }

    private static Map<String, Object> resolveSettings(List<Map<String, Object>> fields, JsonNode settingsNode) {
        var effective = ThemeVisualDocumentValidator.resolveSettings(
                fields, settingsNode != null && settingsNode.isObject() ? settingsNode : null);
        if (effective.isEmpty()) {
            return Map.of();
        }
        return new LinkedHashMap<>(JacksonUtils.MAPPER.convertValue(effective, SETTINGS_TYPE));
    }

    private static String textOrNull(JsonNode node) {
        return node != null && node.isString() ? node.asString() : null;
    }
}
