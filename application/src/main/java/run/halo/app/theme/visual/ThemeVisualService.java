package run.halo.app.theme.visual;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerErrorException;
import org.springframework.web.server.ServerWebInputException;
import reactor.core.publisher.Mono;
import run.halo.app.core.extension.Theme;
import run.halo.app.core.extension.ThemeVisual;
import run.halo.app.extension.ConfigMap;
import run.halo.app.extension.ReactiveExtensionClient;
import run.halo.app.infra.exception.NotFoundException;
import run.halo.app.infra.utils.JacksonUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.node.ObjectNode;

/** Reads and writes theme visual documents in their dedicated ConfigMap. */
@Component
@RequiredArgsConstructor
public class ThemeVisualService {

    private final ReactiveExtensionClient client;

    /**
     * Fetch a theme's visual manifest and declared templates.
     *
     * @param themeName theme metadata.name
     * @return manifest detail
     */
    public Mono<ThemeVisualDetail> getDetail(String themeName) {
        return fetchManifest(themeName)
                .map(manifest -> new ThemeVisualDetail(
                        manifest,
                        manifest.getSpec().getTemplates() == null
                                ? List.of()
                                : List.copyOf(manifest.getSpec().getTemplates())));
    }

    /**
     * Fetch a document. A template without stored data starts from its default sections.
     *
     * @param themeName theme metadata.name
     * @param templateName template name
     * @return document and revision
     */
    public Mono<ThemeVisualDocumentView> getDocument(String themeName, String templateName) {
        return fetchManifest(themeName).flatMap(manifest -> {
            var template = resolveThemeVisualTemplate(manifest, templateName);
            return fetchConfigMap(themeName).map(configMap -> {
                var key = template.getStorage().getKey();
                var json =
                        configMap.getData() == null ? null : configMap.getData().get(key);
                var document = json == null
                        ? ThemeVisualDocumentValidator.createInitialDocument(template)
                        : parseDocument(json);
                return new ThemeVisualDocumentView(template, document, revisionOf(configMap));
            });
        });
    }

    /**
     * Save a document after validating it and checking the expected revision.
     *
     * @param themeName theme metadata.name
     * @param templateName template name
     * @param request full document and expected revision
     * @return saved document and new revision
     */
    public Mono<ThemeVisualDocumentView> saveDocument(
            String themeName, String templateName, SaveThemeVisualDocumentRequest request) {
        if (request == null || request.document() == null) {
            return Mono.error(new ServerWebInputException("Required request body or document is missing."));
        }
        if (StringUtils.isBlank(request.expectedRevision())) {
            return Mono.error(new ServerWebInputException("Required field 'expectedRevision' is missing."));
        }
        var document = request.document();
        var serialized = JacksonUtils.objectToJson(document);
        if (serialized.getBytes(java.nio.charset.StandardCharsets.UTF_8).length
                > ThemeVisualDocumentValidator.MAX_DOCUMENT_BYTES) {
            return Mono.error(new ThemeVisualDocumentValidationException(
                    "$", "must not exceed " + ThemeVisualDocumentValidator.MAX_DOCUMENT_BYTES + " bytes"));
        }

        return fetchManifest(themeName).flatMap(manifest -> {
            var template = resolveThemeVisualTemplate(manifest, templateName);
            ThemeVisualDocumentValidator.validate(document, manifest, template);
            return fetchConfigMap(themeName).flatMap(configMap -> {
                if (!Objects.equals(revisionOf(configMap), request.expectedRevision())) {
                    return Mono.error(conflict());
                }
                var key = template.getStorage().getKey();
                var data = configMap.getData() == null
                        ? new LinkedHashMap<String, String>()
                        : new LinkedHashMap<>(configMap.getData());
                data.put(key, serialized);
                configMap.setData(data);
                return client.update(configMap)
                        .map(updated -> new ThemeVisualDocumentView(template, document, revisionOf(updated)))
                        .onErrorMap(ConcurrencyFailureException.class::isInstance, error -> conflict());
            });
        });
    }

    private Mono<ThemeVisual> fetchManifest(String themeName) {
        return client.fetch(Theme.class, themeName)
                .switchIfEmpty(Mono.error(() -> new NotFoundException("Theme not found.")))
                .then(client.fetch(ThemeVisual.class, themeName))
                .switchIfEmpty(Mono.error(() -> new NotFoundException("Theme visual manifest not found.")));
    }

    private Mono<ConfigMap> fetchConfigMap(String themeName) {
        return client.fetch(ConfigMap.class, ThemeVisualStorage.configMapName(themeName))
                .switchIfEmpty(Mono.error(() -> new NotFoundException("Theme visual ConfigMap is not ready.")));
    }

    private static ThemeVisual.Template resolveThemeVisualTemplate(ThemeVisual manifest, String templateName) {
        var template = ThemeVisualStorage.findTemplate(manifest, templateName)
                .orElseThrow(() -> new NotFoundException("Theme visual template not found: " + templateName));
        var storage = template.getStorage();
        if (storage == null
                || !ThemeVisual.STORAGE_TYPE_THEME_VISUAL.equals(storage.getType())
                || StringUtils.isBlank(storage.getKey())) {
            throw new ServerWebInputException("Template '" + templateName + "' does not use theme-visual storage.");
        }
        return template;
    }

    private static ObjectNode parseDocument(String json) {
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

    private static String revisionOf(ConfigMap configMap) {
        if (configMap.getMetadata() == null || configMap.getMetadata().getVersion() == null) {
            throw new ServerErrorException("Theme visual ConfigMap revision is missing.", null);
        }
        return configMap.getMetadata().getVersion().toString();
    }

    private static ResponseStatusException conflict() {
        return new ResponseStatusException(HttpStatus.CONFLICT, "problemDetail.conflict");
    }
}
