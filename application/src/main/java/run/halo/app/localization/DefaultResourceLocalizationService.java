package run.halo.app.localization;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import run.halo.app.extension.ConfigMap;
import run.halo.app.extension.Extension;
import run.halo.app.plugin.extensionpoint.ExtensionGetter;

/**
 * Applies the public presentation guard and delegates projection to the enabled extension.
 *
 * <p>Core keeps the scope decision and the bounded fallback so a disabled, missing or failing projector cannot break a
 * public page. Descriptor validation and field projection belong to {@link ResourceLocalizationProjector}. No
 * projection cache is kept: every batch checks the current source and translation revisions.
 *
 * @since 2.28.0
 */
@Slf4j
@Component
public class DefaultResourceLocalizationService implements ResourceLocalizationService {
    private static final Duration PROJECTION_TIMEOUT = Duration.ofSeconds(2);
    private final ExtensionGetter extensionGetter;
    private final ObjectMapper mapper;

    @Autowired
    public DefaultResourceLocalizationService(ExtensionGetter extensionGetter, ObjectMapper mapper) {
        this.extensionGetter = extensionGetter;
        this.mapper = mapper.copy()
                .configure(com.fasterxml.jackson.databind.cfg.JsonNodeFeature.STRIP_TRAILING_BIGDECIMAL_ZEROES, false);
    }

    @Override
    public Mono<ConfigMap> localizeSettings(ConfigMap source, LocalizationContext context) {
        if (!context.enabled() || !publicScope(context)) {
            return Mono.just(source);
        }
        return delegate(projector -> projector.localizeSettings(copySettings(source), context))
                .map(projected -> settingsData(source, projected))
                .defaultIfEmpty(source)
                .onErrorResume(error ->
                        fallback("Settings localization failed; returning source configuration", error, source));
    }

    @Override
    public <T extends Extension> Mono<T> localize(T source, LocalizationContext context) {
        return localizeAll(List.of(source), context).map(List::getFirst);
    }

    @Override
    public <T extends Extension> Mono<List<T>> localizeAll(List<T> sources, LocalizationContext context) {
        if (!context.enabled() || sources.isEmpty()) {
            return Mono.just(sources);
        }
        return delegate(projector -> projector.localizeAll(sources, context))
                .defaultIfEmpty(sources)
                .onErrorResume(
                        error -> fallback("Resource localization failed; returning source batch", error, sources));
    }

    @Override
    public Mono<Map<String, String>> localizeFields(
            ResourceReference subject,
            Map<String, String> sources,
            List<LocalizableDocument> documents,
            LocalizationContext context) {
        if (!subject.isExtension()) {
            return Mono.error(new IllegalArgumentException("The descriptor-aware overload requires an Extension "
                    + "reference; use the explicit field-list overload for external resources"));
        }
        if (!context.enabled()) {
            return Mono.just(sources);
        }
        return delegate(projector -> projector.localizeFields(subject, sources, documents, context))
                .defaultIfEmpty(sources)
                .onErrorResume(
                        error -> fallback("Content localization failed; returning source fields", error, sources));
    }

    @Override
    public Mono<Map<String, String>> localizeFields(
            ResourceReference subject,
            List<LocalizableField> fields,
            Map<String, String> sources,
            List<LocalizableDocument> documents,
            LocalizationContext context) {
        if (!context.enabled()) {
            return Mono.just(sources);
        }
        return delegate(projector -> projector.localizeFields(subject, fields, sources, documents, context))
                .defaultIfEmpty(sources)
                .onErrorResume(
                        error -> fallback("Content localization failed; returning source fields", error, sources));
    }

    private <T> Mono<T> delegate(Projection<T> projection) {
        return extensionGetter
                .getEnabledExtension(ResourceLocalizationProjector.class)
                .flatMap(projector -> Mono.defer(() -> projection.project(projector))
                        .contextWrite(reactor -> reactor.delete(LocalizationContext.class)))
                .timeout(PROJECTION_TIMEOUT);
    }

    private <T> Mono<T> fallback(String message, Throwable error, T source) {
        if (error instanceof ResourceLocalizationDescriptorException) {
            return Mono.error(error);
        }
        log.warn(message, error);
        return Mono.just(source);
    }

    private ConfigMap settingsData(ConfigMap source, ConfigMap projected) {
        if (Objects.equals(source.getData(), projected.getData())) {
            return source;
        }
        var copy = copySettings(source);
        copy.setData(projected.getData() == null ? null : new LinkedHashMap<>(projected.getData()));
        return copy;
    }

    private ConfigMap copySettings(ConfigMap source) {
        return mapper.convertValue(source, ConfigMap.class);
    }

    private static boolean publicScope(LocalizationContext context) {
        return context.scope() == LocalizationScope.PUBLIC_PAGE || context.scope() == LocalizationScope.PUBLIC_API;
    }

    @FunctionalInterface
    private interface Projection<T> {
        Mono<T> project(ResourceLocalizationProjector projector);
    }
}
