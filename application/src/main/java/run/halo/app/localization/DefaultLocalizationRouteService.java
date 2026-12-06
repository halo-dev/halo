package run.halo.app.localization;

import com.github.benmanes.caffeine.cache.AsyncCache;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import run.halo.app.plugin.extensionpoint.ExtensionGetter;

/** Default aggregation of public route declarations from Core and enabled plugins. */
@Slf4j
@Component
public class DefaultLocalizationRouteService implements LocalizationRouteService {
    private static final Duration PROVIDER_TIMEOUT = Duration.ofSeconds(2);
    private static final Duration CACHE_TTL = Duration.ofSeconds(2);
    private static final int MATCH_CACHE_SIZE = 1024;

    private final ExtensionGetter extensionGetter;
    private final List<LocalizationRouteProvider> coreProviders;
    private final AsyncCache<String, Set<String>> claimedPrefixCache =
            Caffeine.newBuilder().expireAfterWrite(CACHE_TTL).buildAsync();
    private final AsyncCache<RouteQuery, Boolean> matchCache = Caffeine.newBuilder()
            .expireAfterWrite(CACHE_TTL)
            .maximumSize(MATCH_CACHE_SIZE)
            .buildAsync();

    @Autowired
    public DefaultLocalizationRouteService(
            ExtensionGetter extensionGetter, List<LocalizationRouteProvider> coreProviders) {
        this.extensionGetter = extensionGetter;
        this.coreProviders = List.copyOf(coreProviders);
    }

    DefaultLocalizationRouteService(ExtensionGetter extensionGetter) {
        this(extensionGetter, List.of());
    }

    @Override
    public Mono<Set<String>> claimedPrefixes() {
        return Mono.fromFuture(() -> claimedPrefixCache.get(
                        "claimed-prefixes",
                        (key, executor) -> computeClaimedPrefixes().toFuture()))
                .onErrorResume(error -> {
                    claimedPrefixCache.synchronous().invalidateAll();
                    return Mono.error(error);
                });
    }

    private Mono<Set<String>> computeClaimedPrefixes() {
        return providers()
                .concatMap(provider -> safe(provider, "claimedPrefixes", provider::claimedPrefixes, Set.of())
                        .defaultIfEmpty(Set.of()))
                .reduce(new HashSet<String>(), (prefixes, claimed) -> {
                    prefixes.addAll(claimed);
                    return prefixes;
                })
                .map(Set::copyOf)
                .defaultIfEmpty(Set.of());
    }

    @Override
    public Mono<Boolean> matches(String path, HttpMethod method) {
        var query = new RouteQuery(path, method);
        return Mono.fromFuture(() -> matchCache.get(
                        query,
                        (key, executor) ->
                                computeMatches(key.path(), key.method()).toFuture()))
                .onErrorResume(error -> {
                    matchCache.synchronous().invalidateAll();
                    return Mono.error(error);
                });
    }

    private Mono<Boolean> computeMatches(String path, HttpMethod method) {
        return providers()
                .concatMap(provider -> safe(provider, "matches", () -> provider.matches(path, method), false)
                        .defaultIfEmpty(false))
                .any(Boolean.TRUE::equals)
                .defaultIfEmpty(false);
    }

    private record RouteQuery(String path, HttpMethod method) {}

    private static <T> Mono<T> safe(
            LocalizationRouteProvider provider, String operation, Supplier<Mono<T>> call, T fallback) {
        return Mono.defer(call).timeout(PROVIDER_TIMEOUT).onErrorResume(error -> {
            log.warn(
                    "Ignoring failed {} from localization route provider {}",
                    operation,
                    provider.getClass().getName(),
                    error);
            return Mono.just(fallback);
        });
    }

    private Flux<LocalizationRouteProvider> providers() {
        var coreTypes = coreProviders.stream()
                .map(provider -> provider.getClass().getName())
                .collect(java.util.stream.Collectors.toSet());
        return Flux.concat(
                Flux.fromIterable(coreProviders),
                extensionGetter
                        .getEnabledExtensions(LocalizationRouteProvider.class)
                        .filter(provider ->
                                !coreTypes.contains(provider.getClass().getName())));
    }
}
