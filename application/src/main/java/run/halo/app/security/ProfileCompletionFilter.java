package run.halo.app.security;

import static org.springframework.security.web.server.util.matcher.ServerWebExchangeMatchers.pathMatchers;

import java.util.Optional;
import java.util.Set;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.web.server.DefaultServerRedirectStrategy;
import org.springframework.security.web.server.ServerRedirectStrategy;
import org.springframework.security.web.server.savedrequest.ServerRequestCache;
import org.springframework.security.web.server.util.matcher.AndServerWebExchangeMatcher;
import org.springframework.security.web.server.util.matcher.NegatedServerWebExchangeMatcher;
import org.springframework.security.web.server.util.matcher.OrServerWebExchangeMatcher;
import org.springframework.security.web.server.util.matcher.ServerWebExchangeMatcher;
import org.springframework.web.reactive.function.server.ServerResponse;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;
import run.halo.app.infra.SystemConfigFetcher;
import run.halo.app.infra.SystemSetting;
import run.halo.app.infra.SystemSetting.IncompleteUserPolicy;
import run.halo.app.infra.exception.Exceptions;
import run.halo.app.infra.utils.HaloUtils;
import run.halo.app.security.authentication.WebExchangeMatchers;
import run.halo.app.security.authorization.AuthorityUtils;
import run.halo.app.security.profile.ProfileCompletionFlow;
import run.halo.app.security.profile.ProfileCompletionStep;

class ProfileCompletionFilter implements WebFilter {

    private static final String SUPER_ROLE_AUTHORITY = AuthorityUtils.ROLE_PREFIX + AuthorityUtils.SUPER_ROLE_NAME;

    private static final Set<HttpMethod> READ_ONLY_METHODS =
            Set.of(HttpMethod.GET, HttpMethod.HEAD, HttpMethod.OPTIONS);

    private static final Set<String> READ_ONLY_POST_PATHS = Set.of("/apis/api.halo.run/v1alpha1/indices/-/search");

    private final ProfileCompletionFlow profileCompletionFlow;

    private final SystemConfigFetcher systemConfigFetcher;

    private final ServerRequestCache requestCache;

    private final ServerResponse.Context responseContext;

    private final MessageSource messageSource;

    private final AuthenticationTrustResolver authenticationTrustResolver = new AuthenticationTrustResolverImpl();

    private final ServerRedirectStrategy redirectStrategy = new DefaultServerRedirectStrategy();

    private final ServerWebExchangeMatcher exemptMatcher;

    private final Set<String> readOnlyAllowedPaths;

    private final ServerWebExchangeMatcher navigationMatcher = createNavigationMatcher();

    ProfileCompletionFilter(
            ProfileCompletionFlow profileCompletionFlow,
            SystemConfigFetcher systemConfigFetcher,
            ServerRequestCache requestCache,
            ServerResponse.Context responseContext,
            MessageSource messageSource) {
        this.profileCompletionFlow = profileCompletionFlow;
        this.systemConfigFetcher = systemConfigFetcher;
        this.requestCache = requestCache;
        this.responseContext = responseContext;
        this.messageSource = messageSource;
        this.exemptMatcher = createExemptMatcher(profileCompletionFlow);
        this.readOnlyAllowedPaths = Optional.ofNullable(profileCompletionFlow.readOnlyAllowedPaths())
                .orElseGet(Set::of);
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        return exemptMatcher.matches(exchange).flatMap(result -> {
            if (result.isMatch()) {
                return chain.filter(exchange);
            }
            return pendingStep(exchange)
                    .map(Optional::of)
                    .defaultIfEmpty(Optional.empty())
                    .flatMap(pending -> pending.map(value -> handleIncompleteUser(exchange, value))
                            .orElseGet(() -> chain.filter(exchange)));
        });
    }

    private Mono<PendingStep> pendingStep(ServerWebExchange exchange) {
        return ReactiveSecurityContextHolder.getContext()
                .map(context -> context.getAuthentication())
                .filter(authenticationTrustResolver::isAuthenticated)
                .filter(authentication -> !(authentication instanceof OAuth2AuthenticationToken))
                .filter(authentication -> !hasSuperRole(authentication))
                .flatMap(authentication -> policy().flatMap(policy -> {
                    if (policy == IncompleteUserPolicy.off) {
                        return Mono.empty();
                    }
                    if (policy == IncompleteUserPolicy.readonly && isAllowedInReadOnlyMode(exchange)) {
                        return Mono.empty();
                    }
                    return profileCompletionFlow
                            .findNext(authentication.getName())
                            .map(step -> new PendingStep(policy, step));
                }));
    }

    private Mono<IncompleteUserPolicy> policy() {
        return systemConfigFetcher
                .fetch(SystemSetting.User.GROUP, SystemSetting.User.class)
                .mapNotNull(SystemSetting.User::getIncompleteUserPolicy)
                .defaultIfEmpty(IncompleteUserPolicy.off);
    }

    private boolean isAllowedInReadOnlyMode(ServerWebExchange exchange) {
        var request = exchange.getRequest();
        var method = request.getMethod();
        var path = request.getPath().pathWithinApplication().value();
        return READ_ONLY_METHODS.contains(method)
                || readOnlyAllowedPaths.contains(path)
                || (HttpMethod.POST.equals(method) && READ_ONLY_POST_PATHS.contains(path));
    }

    private Mono<Void> handleIncompleteUser(ServerWebExchange exchange, PendingStep pending) {
        var step = pending.step();
        if (pending.policy() == IncompleteUserPolicy.readonly) {
            return writeProblem(
                    exchange, step, "problemDetail.profile.readonly.", "problemDetail.title.profileReadOnlyRequired");
        }
        return navigationMatcher.matches(exchange).flatMap(result -> {
            if (result.isMatch() && !HaloUtils.isXhr(exchange.getRequest().getHeaders())) {
                return requestCache
                        .saveRequest(exchange)
                        .then(redirectStrategy.sendRedirect(exchange, step.location()));
            }
            return writeProblem(
                    exchange, step, "problemDetail.profile.", "problemDetail.title.profileCompletionRequired");
        });
    }

    private Mono<Void> writeProblem(
            ServerWebExchange exchange, ProfileCompletionStep step, String detailKeyPrefix, String titleKey) {
        var locale = Exceptions.getLocale(exchange);
        var detail = messageSource.getMessage(detailKeyPrefix + step.problemType(), null, step.problemDetail(), locale);
        var problem = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, detail);
        problem.setTitle(messageSource.getMessage(titleKey, null, problem.getTitle(), locale));
        problem.setType(step.problemType());
        return ServerResponse.status(HttpStatus.FORBIDDEN)
                .contentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyValue(problem)
                .flatMap(response -> response.writeTo(exchange, responseContext));
    }

    private static boolean hasSuperRole(Authentication authentication) {
        return authentication.getAuthorities().stream()
                .anyMatch(authority -> SUPER_ROLE_AUTHORITY.equals(authority.getAuthority()));
    }

    private static ServerWebExchangeMatcher createExemptMatcher(ProfileCompletionFlow profileCompletionFlow) {
        var paths = pathMatchers(
                "/oauth2/authorization/**",
                "/login/**",
                "/signup",
                "/password-reset/**",
                "/logout",
                "/logout/impersonate",
                "/sudo",
                "/sudo/**",
                "/complete-profile/**",
                "/system/setup",
                "/error",
                "/favicon.ico");
        return Optional.ofNullable(profileCompletionFlow.exemptMatcher())
                .flatMap(matcher -> matcher)
                .map(requirementMatcher ->
                        (ServerWebExchangeMatcher) new OrServerWebExchangeMatcher(paths, requirementMatcher))
                .orElse(paths);
    }

    private static ServerWebExchangeMatcher createNavigationMatcher() {
        return new AndServerWebExchangeMatcher(
                pathMatchers(HttpMethod.GET, "/**"),
                WebExchangeMatchers.ignoringMediaTypeAll(MediaType.TEXT_HTML),
                new NegatedServerWebExchangeMatcher(pathMatchers("/api/**", "/apis/**", "/actuator/**")));
    }

    private record PendingStep(IncompleteUserPolicy policy, ProfileCompletionStep step) {}
}
