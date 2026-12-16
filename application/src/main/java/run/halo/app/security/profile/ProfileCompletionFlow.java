package run.halo.app.security.profile;

import java.net.URI;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.web.server.savedrequest.ServerRequestCache;
import org.springframework.security.web.server.util.matcher.OrServerWebExchangeMatcher;
import org.springframework.security.web.server.util.matcher.ServerWebExchangeMatcher;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Coordinates ordered profile-completion requirements and continuation redirects. */
@Component
public class ProfileCompletionFlow {

    private static final URI DEFAULT_REDIRECT_URI = URI.create("/uc");

    private final ServerRequestCache requestCache;

    private final List<ProfileCompletionRequirement> requirements;

    private final Optional<ServerWebExchangeMatcher> exemptMatcher;

    private final Set<String> readOnlyAllowedPaths;

    public ProfileCompletionFlow(
            ServerRequestCache requestCache, ObjectProvider<ProfileCompletionRequirement> requirements) {
        this.requestCache = requestCache;
        this.requirements = requirements.orderedStream().toList();
        this.exemptMatcher = buildExemptMatcher(this.requirements);
        this.readOnlyAllowedPaths = this.requirements.stream()
                .flatMap(requirement -> requirement.readOnlyAllowedPaths().stream())
                .collect(Collectors.toUnmodifiableSet());
    }

    /** Returns the first required profile-completion step for the user. */
    public Mono<ProfileCompletionStep> findNext(String username) {
        return Flux.fromIterable(requirements)
                .concatMap(requirement -> requirement.evaluate(username))
                .next();
    }

    /** Returns the next completion page, the saved request, or the user-center fallback. */
    public Mono<URI> getRedirectUri(String username, ServerWebExchange exchange) {
        return findNext(username)
                .map(ProfileCompletionStep::location)
                .switchIfEmpty(Mono.defer(() -> getRedirectUriAfterCompletion(exchange)));
    }

    /** Returns the saved request or the user-center fallback after all requirements are complete. */
    public Mono<URI> getRedirectUriAfterCompletion(ServerWebExchange exchange) {
        return requestCache.getRedirectUri(exchange).defaultIfEmpty(DEFAULT_REDIRECT_URI);
    }

    /** Returns the aggregated matcher for endpoints exempted by requirements, if any. */
    public Optional<ServerWebExchangeMatcher> exemptMatcher() {
        return exemptMatcher;
    }

    /** Returns the aggregated verification paths allowed for write requests under read-only mode. */
    public Set<String> readOnlyAllowedPaths() {
        return readOnlyAllowedPaths;
    }

    /** Returns whether any requirement other than {@code excluded} is explicitly enabled. */
    public Mono<Boolean> hasEnabledRequirementExcluding(Class<? extends ProfileCompletionRequirement> excluded) {
        return Flux.fromIterable(requirements)
                .filter(requirement -> !excluded.isInstance(requirement))
                .concatMap(ProfileCompletionRequirement::isEnabled)
                .any(Boolean::booleanValue);
    }

    private static Optional<ServerWebExchangeMatcher> buildExemptMatcher(
            List<ProfileCompletionRequirement> requirements) {
        var matchers = requirements.stream()
                .map(ProfileCompletionRequirement::exemptMatcher)
                .flatMap(Optional::stream)
                .toList();
        if (matchers.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(matchers.size() == 1 ? matchers.getFirst() : new OrServerWebExchangeMatcher(matchers));
    }
}
