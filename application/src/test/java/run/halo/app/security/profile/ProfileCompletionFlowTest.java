package run.halo.app.security.profile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.HttpMethod;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.web.server.savedrequest.ServerRequestCache;
import org.springframework.security.web.server.util.matcher.ServerWebExchangeMatcher;
import org.springframework.security.web.server.util.matcher.ServerWebExchangeMatchers;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import run.halo.app.core.extension.User;
import run.halo.app.core.user.service.UserService;
import run.halo.app.infra.SystemConfigFetcher;
import run.halo.app.infra.SystemSetting;

class ProfileCompletionFlowTest {

    private static final String USERNAME = "alice";

    private final UserService userService = mock(UserService.class);
    private final SystemConfigFetcher systemConfigFetcher = mock(SystemConfigFetcher.class);
    private final ServerRequestCache requestCache = mock(ServerRequestCache.class);

    @Test
    void shouldReturnFirstRequiredStepInProviderOrder() {
        var emailStep = new ProfileCompletionStep(
                URI.create("/complete-profile"), URI.create("email-not-set"), "A verified email address is required.");
        var phoneStep = new ProfileCompletionStep(
                URI.create("/complete-profile/phone"),
                URI.create("phone-not-set"),
                "A verified phone number is required.");
        var flow = flow(username -> Mono.just(emailStep), username -> Mono.just(phoneStep));

        StepVerifier.create(flow.findNext(USERNAME)).expectNext(emailStep).verifyComplete();
    }

    @Test
    void shouldSkipDisabledEmailRequirementBeforeLoadingUser() {
        var flow = flow(new EmailProfileCompletionRequirement(systemConfigFetcher, userService));
        var setting = new SystemSetting.User();
        setting.setMustVerifyEmailOnRegistration(false);
        when(systemConfigFetcher.fetch(SystemSetting.User.GROUP, SystemSetting.User.class))
                .thenReturn(Mono.just(setting));
        when(userService.getUser(USERNAME))
                .thenReturn(Mono.error(new AssertionError("Disabled requirements must not load the user")));

        StepVerifier.create(flow.findNext(USERNAME)).verifyComplete();

        verify(userService, never()).getUser(USERNAME);
    }

    @Test
    void shouldUseRequiredStepBeforeSavedRequest() {
        var phoneStep = new ProfileCompletionStep(
                URI.create("/complete-profile/phone"),
                URI.create("phone-not-set"),
                "A verified phone number is required.");
        var flow = flow(username -> Mono.just(phoneStep));
        var exchange = exchange();

        StepVerifier.create(flow.getRedirectUri(USERNAME, exchange))
                .expectNext(phoneStep.location())
                .verifyComplete();

        verify(requestCache, never()).getRedirectUri(exchange);
    }

    @Test
    void shouldUseSavedRequestWhenProfileIsComplete() {
        var flow = flow();
        var exchange = exchange();
        when(requestCache.getRedirectUri(exchange)).thenReturn(Mono.just(URI.create("/dashboard")));

        StepVerifier.create(flow.getRedirectUri(USERNAME, exchange))
                .expectNext(URI.create("/dashboard"))
                .verifyComplete();
    }

    @Test
    void shouldDefaultToUserCenterWhenProfileIsCompleteAndRequestIsNotSaved() {
        var flow = flow();
        var exchange = exchange();
        when(requestCache.getRedirectUri(exchange)).thenReturn(Mono.empty());

        StepVerifier.create(flow.getRedirectUri(USERNAME, exchange))
                .expectNext(URI.create("/uc"))
                .verifyComplete();
    }

    @Test
    void emailRequirementShouldRequireVerifiedEmailWhenPolicyIsEnabled() {
        var user = new User();
        user.getSpec().setEmailVerified(false);
        var setting = new SystemSetting.User();
        setting.setMustVerifyEmailOnRegistration(true);

        when(systemConfigFetcher.fetch(SystemSetting.User.GROUP, SystemSetting.User.class))
                .thenReturn(Mono.just(setting));
        when(userService.getUser(USERNAME)).thenReturn(Mono.just(user));
        var requirement = new EmailProfileCompletionRequirement(systemConfigFetcher, userService);

        StepVerifier.create(requirement.evaluate(USERNAME))
                .expectNext(new ProfileCompletionStep(
                        URI.create("/complete-profile"),
                        URI.create("email-not-set"),
                        "A verified email address is required."))
                .verifyComplete();
    }

    @Test
    void emailRequirementShouldRejectVerifiedFlagWithoutEmail() {
        var user = new User();
        user.getSpec().setEmailVerified(true);
        var setting = new SystemSetting.User();
        setting.setMustVerifyEmailOnRegistration(true);
        when(systemConfigFetcher.fetch(SystemSetting.User.GROUP, SystemSetting.User.class))
                .thenReturn(Mono.just(setting));
        when(userService.getUser(USERNAME)).thenReturn(Mono.just(user));

        var requirement = new EmailProfileCompletionRequirement(systemConfigFetcher, userService);

        StepVerifier.create(requirement.evaluate(USERNAME))
                .expectNext(new ProfileCompletionStep(
                        URI.create("/complete-profile"),
                        URI.create("email-not-set"),
                        "A verified email address is required."))
                .verifyComplete();
    }

    @Test
    void emailRequirementShouldBeCompleteWhenEmailIsVerifiedOrPolicyIsDisabled() {
        var requirement = new EmailProfileCompletionRequirement(systemConfigFetcher, userService);
        var user = new User();
        var setting = new SystemSetting.User();

        user.getSpec().setEmail("alice@example.com");
        user.getSpec().setEmailVerified(true);
        setting.setMustVerifyEmailOnRegistration(true);
        when(systemConfigFetcher.fetch(SystemSetting.User.GROUP, SystemSetting.User.class))
                .thenReturn(Mono.just(setting));
        when(userService.getUser(USERNAME)).thenReturn(Mono.just(user));
        StepVerifier.create(requirement.evaluate(USERNAME)).verifyComplete();

        user.getSpec().setEmailVerified(false);
        setting.setMustVerifyEmailOnRegistration(false);
        StepVerifier.create(requirement.evaluate(USERNAME)).verifyComplete();
    }

    @Test
    void emailRequirementShouldRequireVerifiedEmailWhenPolicyEnforcesVerification() {
        var requirement = new EmailProfileCompletionRequirement(systemConfigFetcher, userService);
        var user = new User();
        var setting = new SystemSetting.User();

        user.getSpec().setEmail("alice@example.com");
        user.getSpec().setEmailVerified(false);
        setting.setMustVerifyEmailOnRegistration(false);
        setting.setIncompleteUserPolicy(SystemSetting.IncompleteUserPolicy.readonly);
        when(systemConfigFetcher.fetch(SystemSetting.User.GROUP, SystemSetting.User.class))
                .thenReturn(Mono.just(setting));
        when(userService.getUser(USERNAME)).thenReturn(Mono.just(user));

        StepVerifier.create(requirement.evaluate(USERNAME))
                .expectNext(new ProfileCompletionStep(
                        URI.create("/complete-profile"),
                        URI.create("email-not-set"),
                        "A verified email address is required."))
                .verifyComplete();
    }

    @Test
    void emailRequirementShouldSkipFallbackWhenAnotherRequirementIsEnabled() {
        var setting = new SystemSetting.User();
        setting.setMustVerifyEmailOnRegistration(false);
        setting.setIncompleteUserPolicy(SystemSetting.IncompleteUserPolicy.readonly);
        when(systemConfigFetcher.fetch(SystemSetting.User.GROUP, SystemSetting.User.class))
                .thenReturn(Mono.just(setting));

        ProfileCompletionRequirement otherRequirement = new ProfileCompletionRequirement() {
            @Override
            public Mono<ProfileCompletionStep> evaluate(String username) {
                return Mono.empty();
            }

            @Override
            public Mono<Boolean> isEnabled() {
                return Mono.just(true);
            }
        };
        @SuppressWarnings("unchecked")
        var provider = (ObjectProvider<ProfileCompletionRequirement>) mock(ObjectProvider.class);
        var requirement = new EmailProfileCompletionRequirement(systemConfigFetcher, userService, provider);
        when(provider.orderedStream()).thenAnswer(ignored -> Stream.of(requirement, otherRequirement));

        StepVerifier.create(requirement.evaluate(USERNAME)).verifyComplete();

        verify(userService, never()).getUser(USERNAME);
    }

    @Test
    void emailRequirementShouldRequireEmailWhenExplicitlyEnabledAlongsideAnotherRequirement() {
        var user = new User();
        user.getSpec().setEmail("alice@example.com");
        user.getSpec().setEmailVerified(false);
        var setting = new SystemSetting.User();
        setting.setMustVerifyEmailOnRegistration(true);
        setting.setIncompleteUserPolicy(SystemSetting.IncompleteUserPolicy.blocked);
        when(systemConfigFetcher.fetch(SystemSetting.User.GROUP, SystemSetting.User.class))
                .thenReturn(Mono.just(setting));
        when(userService.getUser(USERNAME)).thenReturn(Mono.just(user));

        ProfileCompletionRequirement otherRequirement = new ProfileCompletionRequirement() {
            @Override
            public Mono<ProfileCompletionStep> evaluate(String username) {
                return Mono.empty();
            }

            @Override
            public Mono<Boolean> isEnabled() {
                return Mono.just(true);
            }
        };
        @SuppressWarnings("unchecked")
        var provider = (ObjectProvider<ProfileCompletionRequirement>) mock(ObjectProvider.class);
        var requirement = new EmailProfileCompletionRequirement(systemConfigFetcher, userService, provider);
        when(provider.orderedStream()).thenAnswer(ignored -> Stream.of(requirement, otherRequirement));

        StepVerifier.create(requirement.evaluate(USERNAME))
                .expectNext(new ProfileCompletionStep(
                        URI.create("/complete-profile"),
                        URI.create("email-not-set"),
                        "A verified email address is required."))
                .verifyComplete();
    }

    @Test
    void shouldAggregateExemptMatchersReadOnlyPathsAndEnabledRequirements() {
        var emailRequirement = new EmailProfileCompletionRequirement(systemConfigFetcher, userService);
        var customRequirement = new ProfileCompletionRequirement() {
            @Override
            public Mono<ProfileCompletionStep> evaluate(String username) {
                return Mono.empty();
            }

            @Override
            public Mono<Boolean> isEnabled() {
                return Mono.just(true);
            }

            @Override
            public Optional<ServerWebExchangeMatcher> exemptMatcher() {
                return Optional.of(ServerWebExchangeMatchers.pathMatchers(HttpMethod.GET, "/custom/exempt"));
            }

            @Override
            public Set<String> readOnlyAllowedPaths() {
                return Set.of("/apis/uc.api.halo.run/v1alpha1/users/-/custom-verify");
            }
        };
        var flow = flow(emailRequirement, customRequirement);

        assertThat(flow.readOnlyAllowedPaths())
                .contains(
                        "/apis/uc.api.halo.run/v1alpha1/users/-/send-email-verification-code",
                        "/apis/uc.api.halo.run/v1alpha1/users/-/verify-email",
                        "/apis/api.console.halo.run/v1alpha1/users/-/send-email-verification-code",
                        "/apis/api.console.halo.run/v1alpha1/users/-/verify-email",
                        "/apis/uc.api.halo.run/v1alpha1/users/-/custom-verify");

        var exemptMatcher = flow.exemptMatcher().orElseThrow();
        StepVerifier.create(
                        exemptMatcher.matches(MockServerWebExchange.from(MockServerHttpRequest.get("/custom/exempt"))))
                .expectNextMatches(ServerWebExchangeMatcher.MatchResult::isMatch)
                .verifyComplete();

        StepVerifier.create(flow.hasEnabledRequirementExcluding(EmailProfileCompletionRequirement.class))
                .expectNext(true)
                .verifyComplete();
    }

    private static MockServerWebExchange exchange() {
        return MockServerWebExchange.from(MockServerHttpRequest.get("/original"));
    }

    @SafeVarargs
    private ProfileCompletionFlow flow(ProfileCompletionRequirement... requirements) {
        @SuppressWarnings("unchecked")
        var provider = (ObjectProvider<ProfileCompletionRequirement>) mock(ObjectProvider.class);
        when(provider.orderedStream()).thenReturn(Stream.of(requirements));
        return new ProfileCompletionFlow(requestCache, provider);
    }
}
