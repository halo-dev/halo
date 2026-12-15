package run.halo.app.localization;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;
import java.util.function.LongSupplier;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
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
 * <p>Core enforces the public scope, batch size, timeout, element type safety, circuit-breaker fallback, and error
 * isolation so a disabled, absent, slow, or failing provider can never break a public page or API response.
 *
 * @since 2.28.0
 */
@Slf4j
@Component("resourcePresentationService")
public class DefaultResourcePresentationService implements ResourcePresentationService {

    private static final int BATCH_SIZE = 100;
    private static final Duration PROJECTION_TIMEOUT = Duration.ofSeconds(2);
    private static final Duration CIRCUIT_OPEN_DURATION = Duration.ofSeconds(10);
    private static final int FAILURE_THRESHOLD = 3;

    private final ExtensionGetter extensionGetter;
    private final ObjectMapper mapper;
    private final Duration projectionTimeout;
    private final Duration circuitOpenDuration;
    private final LongSupplier nanoTimeSupplier;
    private final AtomicLong circuitOpenUntilNanos = new AtomicLong(0L);
    private final AtomicBoolean probeInFlight = new AtomicBoolean(false);
    private final AtomicInteger consecutiveFailures = new AtomicInteger(0);
    private volatile boolean circuitTripped;

    @Autowired
    public DefaultResourcePresentationService(ExtensionGetter extensionGetter, ObjectMapper mapper) {
        this(extensionGetter, mapper, PROJECTION_TIMEOUT, CIRCUIT_OPEN_DURATION, System::nanoTime);
    }

    DefaultResourcePresentationService(
            ExtensionGetter extensionGetter,
            ObjectMapper mapper,
            Duration projectionTimeout,
            Duration circuitOpenDuration,
            LongSupplier nanoTimeSupplier) {
        this.extensionGetter = Objects.requireNonNull(extensionGetter);
        this.mapper = Objects.requireNonNull(mapper);
        this.projectionTimeout = Objects.requireNonNull(projectionTimeout);
        this.circuitOpenDuration = Objects.requireNonNull(circuitOpenDuration);
        this.nanoTimeSupplier = Objects.requireNonNull(nanoTimeSupplier);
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
                .flatMap(context -> callProvider(
                        provider -> Mono.fromSupplier(() -> provider.localizeUrl(sourceUrl, context)),
                        sourceUrl,
                        "URL presentation failed; returning source URL",
                        false))
                .defaultIfEmpty(sourceUrl);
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
        return callProvider(
                provider -> Mono.defer(() -> provider.localizeExtensions(batch, context))
                        .filter(result -> isValidBatch(result, batch)),
                batch,
                "Resource localization failed; returning source batch",
                true);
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
        return callProvider(
                provider -> Mono.defer(() -> provider.localizeObjects(batch, refExtractor, context))
                        .filter(result -> isValidBatch(result, batch)),
                batch,
                "Domain resource presentation failed; returning source batch",
                true);
    }

    private Mono<ConfigMap> localizeSettings(ConfigMap source, LocalizationContext context) {
        return callProvider(
                provider -> Mono.defer(() -> provider.localizeSettings(copySettings(source), context))
                        .filter(ConfigMap.class::isInstance)
                        .map(projected -> settingsData(source, projected)),
                source,
                "Settings localization failed; returning source configuration",
                true);
    }

    private <R> Mono<R> callProvider(
            Function<ResourceLocalizationProvider, Mono<R>> invocation,
            R fallback,
            String failureMessage,
            boolean warnOnFailure) {
        return Mono.defer(() -> {
            var permit = tryAcquirePermit();
            if (permit == CallPermit.REJECTED) {
                return Mono.just(fallback);
            }
            var recorded = new AtomicBoolean(false);
            return enabledProvider()
                    .flatMap(provider -> invocation
                            .apply(provider)
                            .contextWrite(reactor -> reactor.delete(LocalizationContext.class))
                            .timeout(projectionTimeout)
                            .doOnSuccess(ignored -> {
                                if (recorded.compareAndSet(false, true)) {
                                    recordSuccess(permit);
                                }
                            })
                            .doOnError(error -> {
                                if (recorded.compareAndSet(false, true)) {
                                    recordFailure(permit, error);
                                }
                            }))
                    .doFinally(signal -> {
                        if (permit == CallPermit.PROBE && recorded.compareAndSet(false, true)) {
                            probeInFlight.set(false);
                        }
                    })
                    .defaultIfEmpty(fallback)
                    .onErrorResume(error -> {
                        if (warnOnFailure) {
                            log.warn(failureMessage, error);
                        } else {
                            log.debug(failureMessage, error);
                        }
                        return Mono.just(fallback);
                    });
        });
    }

    private CallPermit tryAcquirePermit() {
        if (!circuitTripped) {
            return CallPermit.ALLOWED;
        }
        long openUntil = circuitOpenUntilNanos.get();
        if (nanoTimeSupplier.getAsLong() - openUntil < 0L) {
            return CallPermit.REJECTED;
        }
        if (probeInFlight.compareAndSet(false, true)) {
            return CallPermit.PROBE;
        }
        return CallPermit.REJECTED;
    }

    private void recordSuccess(CallPermit permit) {
        consecutiveFailures.set(0);
        circuitTripped = false;
        if (permit == CallPermit.PROBE) {
            probeInFlight.set(false);
        }
    }

    private void recordFailure(CallPermit permit, Throwable error) {
        boolean timedOut = error instanceof TimeoutException;
        int failures = consecutiveFailures.incrementAndGet();
        boolean shouldOpen = timedOut || failures >= FAILURE_THRESHOLD || permit == CallPermit.PROBE;
        if (shouldOpen) {
            circuitOpenUntilNanos.set(nanoTimeSupplier.getAsLong() + circuitOpenDuration.toNanos());
            circuitTripped = true;
            log.warn(
                    "Temporarily bypassing localization provider for {} after {} (consecutive failures: {})",
                    circuitOpenDuration,
                    timedOut ? "timeout" : error.getClass().getSimpleName(),
                    failures);
        }
        if (permit == CallPermit.PROBE) {
            probeInFlight.set(false);
        }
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

    private static boolean isValidBatch(List<?> result, List<?> batch) {
        if (result == null || result.size() != batch.size()) {
            log.warn("Localization provider returned unexpected batch size; retaining source batch");
            return false;
        }
        for (int index = 0; index < result.size(); index++) {
            var sourceItem = batch.get(index);
            if (sourceItem == null) {
                continue;
            }
            var projectedItem = result.get(index);
            if (projectedItem == null) {
                log.warn("Localization provider returned a null item; retaining source batch");
                return false;
            }
            if (!sourceItem.getClass().isInstance(projectedItem)) {
                log.warn(
                        "Localization provider returned unexpected item type {} for source type {}; retaining source"
                                + " batch",
                        projectedItem.getClass().getName(),
                        sourceItem.getClass().getName());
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

    private enum CallPermit {
        ALLOWED,
        PROBE,
        REJECTED
    }
}
