package run.halo.app.localization;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import run.halo.app.extension.ConfigMap;
import run.halo.app.extension.Extension;
import run.halo.app.extension.Ref;
import run.halo.app.plugin.extensionpoint.ExtensionGetter;

/**
 * Bounded, fail-safe presentation boundary delegating public display localization to the enabled
 * {@link ResourceLocalizationProvider}.
 *
 * <p>Core enforces the public scope, batch size, timeout, and error fallback so a disabled, absent, or failing provider
 * can never break a public page or API response.
 *
 * @since 2.28.0
 */
@Slf4j
@Component("resourcePresentationService")
public class DefaultResourcePresentationService implements ResourcePresentationService {

    private static final int BATCH_SIZE = 100;
    private static final Duration PROJECTION_TIMEOUT = Duration.ofSeconds(2);

    private final ExtensionGetter extensionGetter;
    private final ObjectMapper mapper;

    public DefaultResourcePresentationService(ExtensionGetter extensionGetter, ObjectMapper mapper) {
        this.extensionGetter = Objects.requireNonNull(extensionGetter);
        this.mapper = mapper.copy()
                .configure(com.fasterxml.jackson.databind.cfg.JsonNodeFeature.STRIP_TRAILING_BIGDECIMAL_ZEROES, false);
    }

    @Override
    public <T extends Extension> Mono<List<T>> presentAll(List<T> sources) {
        if (sources == null || sources.isEmpty()) {
            return Mono.justOrEmpty(sources);
        }
        return publicContext()
                .flatMap(context -> Flux.fromIterable(partition(sources))
                        .concatMap(batch -> presentExtensionBatch(batch, context))
                        .collect(ArrayList<T>::new, ArrayList::addAll)
                        .map(list -> (List<T>) list))
                .defaultIfEmpty(sources);
    }

    @Override
    public <T extends Extension> Flux<T> presentAll(Flux<T> sources) {
        if (sources == null) {
            return Flux.empty();
        }
        return Flux.deferContextual(view -> {
            var context = view.<LocalizationContext>getOrEmpty(LocalizationContext.class);
            if (context.isEmpty() || !isPublicEnabled(context.get())) {
                return sources;
            }
            return sources.buffer(BATCH_SIZE).concatMap(this::presentAll).flatMapIterable(items -> items);
        });
    }

    @Override
    public <T> Mono<List<T>> presentObjects(List<T> sources, Function<T, Ref> refExtractor) {
        Objects.requireNonNull(refExtractor, "Reference extractor is required");
        if (sources == null || sources.isEmpty()) {
            return Mono.justOrEmpty(sources);
        }
        return publicContext()
                .flatMap(context -> Flux.fromIterable(partition(sources))
                        .concatMap(batch -> presentObjectBatch(batch, refExtractor, context))
                        .collect(ArrayList<T>::new, ArrayList::addAll)
                        .map(list -> (List<T>) list))
                .defaultIfEmpty(sources);
    }

    @Override
    public Mono<ConfigMap> presentSettings(ConfigMap source) {
        if (source == null) {
            return Mono.empty();
        }
        return publicContext()
                .flatMap(context -> localizeSettings(source, context))
                .defaultIfEmpty(source);
    }

    @Override
    public Mono<String> presentUrl(String sourceUrl) {
        if (sourceUrl == null || sourceUrl.isBlank()) {
            return Mono.justOrEmpty(sourceUrl);
        }
        return publicContext()
                .flatMap(context -> enabledProvider()
                        .flatMap(provider -> Mono.fromSupplier(() -> provider.localizeUrl(sourceUrl, context))
                                .contextWrite(reactor -> reactor.delete(LocalizationContext.class))))
                .timeout(PROJECTION_TIMEOUT)
                .defaultIfEmpty(sourceUrl)
                .onErrorResume(error -> {
                    log.debug("URL presentation failed; returning source URL", error);
                    return Mono.just(sourceUrl);
                });
    }

    private <T extends Extension> Mono<List<T>> presentExtensionBatch(List<T> batch, LocalizationContext context) {
        boolean allConfigMaps = batch.stream().allMatch(ConfigMap.class::isInstance);
        if (allConfigMaps) {
            return localizeConfigMapBatch(batch, context);
        }
        boolean hasConfigMap = batch.stream().anyMatch(ConfigMap.class::isInstance);
        if (!hasConfigMap) {
            return localizeExtensions(batch, context);
        }
        return localizeMixedBatch(batch, context);
    }

    private <T extends Extension> Mono<List<T>> localizeExtensions(List<T> batch, LocalizationContext context) {
        return enabledProvider()
                .flatMap(provider -> Mono.defer(() -> provider.localizeExtensions(batch, context))
                        .contextWrite(reactor -> reactor.delete(LocalizationContext.class)))
                .filter(result -> validBatchSize(result, batch))
                .timeout(PROJECTION_TIMEOUT)
                .defaultIfEmpty(batch)
                .onErrorResume(error -> {
                    log.warn("Resource localization failed; returning source batch", error);
                    return Mono.just(batch);
                });
    }

    private <T extends Extension> Mono<List<T>> localizeConfigMapBatch(List<T> batch, LocalizationContext context) {
        return Flux.fromIterable(batch)
                .concatMap(item -> localizeSettings((ConfigMap) item, context).map(localized -> {
                    @SuppressWarnings("unchecked")
                    T typed = (T) localized;
                    return typed;
                }))
                .collectList();
    }

    private <T extends Extension> Mono<List<T>> localizeMixedBatch(List<T> batch, LocalizationContext context) {
        var nonConfigMaps = new ArrayList<T>();
        for (var item : batch) {
            if (!(item instanceof ConfigMap)) {
                nonConfigMaps.add(item);
            }
        }
        return localizeExtensions(nonConfigMaps, context).flatMap(localizedNonConfigs -> {
            var iter = localizedNonConfigs.iterator();
            return Flux.fromIterable(batch)
                    .concatMap(item -> {
                        if (item instanceof ConfigMap settings) {
                            return localizeSettings(settings, context).map(localized -> {
                                @SuppressWarnings("unchecked")
                                T typed = (T) localized;
                                return typed;
                            });
                        }
                        return Mono.just(iter.hasNext() ? iter.next() : item);
                    })
                    .collectList();
        });
    }

    private <T> Mono<List<T>> presentObjectBatch(
            List<T> batch, Function<T, Ref> refExtractor, LocalizationContext context) {
        return enabledProvider()
                .flatMap(provider -> Mono.defer(() -> provider.localizeObjects(batch, refExtractor, context))
                        .contextWrite(reactor -> reactor.delete(LocalizationContext.class)))
                .filter(result -> validBatchSize(result, batch))
                .timeout(PROJECTION_TIMEOUT)
                .defaultIfEmpty(batch)
                .onErrorResume(error -> {
                    log.warn("Domain resource presentation failed; returning source batch", error);
                    return Mono.just(batch);
                });
    }

    private Mono<ConfigMap> localizeSettings(ConfigMap source, LocalizationContext context) {
        return enabledProvider()
                .flatMap(provider -> Mono.defer(() -> provider.localizeSettings(copySettings(source), context))
                        .contextWrite(reactor -> reactor.delete(LocalizationContext.class)))
                .map(projected -> settingsData(source, projected))
                .timeout(PROJECTION_TIMEOUT)
                .defaultIfEmpty(source)
                .onErrorResume(error -> {
                    log.warn("Settings localization failed; returning source configuration", error);
                    return Mono.just(source);
                });
    }

    private Mono<ResourceLocalizationProvider> enabledProvider() {
        return extensionGetter.getEnabledExtension(ResourceLocalizationProvider.class);
    }

    private ConfigMap settingsData(ConfigMap source, ConfigMap projected) {
        if (projected == null || (projected.getData() == null && source.getData() != null)) {
            return source;
        }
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

    private static <T> List<List<T>> partition(List<T> sources) {
        var batches = new ArrayList<List<T>>((sources.size() + BATCH_SIZE - 1) / BATCH_SIZE);
        for (int start = 0; start < sources.size(); start += BATCH_SIZE) {
            batches.add(sources.subList(start, Math.min(start + BATCH_SIZE, sources.size())));
        }
        return batches;
    }

    private static boolean validBatchSize(List<?> result, List<?> batch) {
        if (result == null || result.size() != batch.size()) {
            log.warn("Localization provider returned unexpected batch size; retaining source batch");
            return false;
        }
        for (int index = 0; index < result.size(); index++) {
            if (result.get(index) == null && batch.get(index) != null) {
                log.warn("Localization provider returned a null item; retaining source batch");
                return false;
            }
        }
        return true;
    }

    private static boolean isPublicEnabled(LocalizationContext context) {
        if (!context.enabled()) {
            return false;
        }
        return context.scope() == LocalizationScope.PUBLIC_PAGE || context.scope() == LocalizationScope.PUBLIC_API;
    }

    private static Mono<LocalizationContext> publicContext() {
        return LocalizationContext.current().filter(DefaultResourcePresentationService::isPublicEnabled);
    }
}
