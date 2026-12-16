package run.halo.app.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.context.support.ReloadableResourceBundleMessageSource;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.web.server.SecurityWebFiltersOrder;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.user.DefaultOAuth2User;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.server.savedrequest.ServerRequestCache;
import org.springframework.security.web.server.util.matcher.ServerWebExchangeMatchers;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.server.HandlerStrategies;
import org.springframework.web.reactive.function.server.ServerResponse;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import run.halo.app.infra.SystemConfigFetcher;
import run.halo.app.infra.SystemSetting;
import run.halo.app.security.profile.ProfileCompletionFlow;
import run.halo.app.security.profile.ProfileCompletionStep;

class ProfileCompletionFilterTest {

    private static final String USERNAME = "alice";
    private static final String SEARCH_PATH = "/apis/api.halo.run/v1alpha1/indices/-/search";
    private static final ProfileCompletionStep PHONE_STEP = new ProfileCompletionStep(
            URI.create("/complete-profile/phone"), URI.create("phone-not-set"), "A verified phone number is required.");
    private static final ProfileCompletionStep EMAIL_STEP = new ProfileCompletionStep(
            URI.create("/complete-profile"), URI.create("email-not-set"), "A verified email address is required.");

    private final ProfileCompletionFlow profileCompletionFlow = mock(ProfileCompletionFlow.class);
    private final SystemConfigFetcher systemConfigFetcher = mock(SystemConfigFetcher.class);
    private final ServerRequestCache requestCache = mock(ServerRequestCache.class);
    private final WebFilterChain chain = mock(WebFilterChain.class);
    private ProfileCompletionFilter filter;

    @BeforeEach
    void setUp() {
        when(profileCompletionFlow.exemptMatcher()).thenReturn(Optional.empty());
        when(profileCompletionFlow.readOnlyAllowedPaths())
                .thenReturn(Set.of(
                        "/apis/uc.api.halo.run/v1alpha1/users/-/send-email-verification-code",
                        "/apis/uc.api.halo.run/v1alpha1/users/-/verify-email",
                        "/apis/api.console.halo.run/v1alpha1/users/-/send-email-verification-code",
                        "/apis/api.console.halo.run/v1alpha1/users/-/verify-email"));
        filter = new ProfileCompletionFilter(
                profileCompletionFlow, systemConfigFetcher, requestCache, responseContext(), messageSource());
        clearInvocations(profileCompletionFlow);
        withPolicy(SystemSetting.IncompleteUserPolicy.blocked);
    }

    private void withPolicy(SystemSetting.IncompleteUserPolicy policy) {
        var setting = new SystemSetting.User();
        setting.setIncompleteUserPolicy(policy);
        when(systemConfigFetcher.fetch(SystemSetting.User.GROUP, SystemSetting.User.class))
                .thenReturn(Mono.just(setting));
    }

    private static ReloadableResourceBundleMessageSource messageSource() {
        var messages = new ReloadableResourceBundleMessageSource();
        messages.setBasename("file:src/main/resources/config/i18n/messages");
        messages.setDefaultEncoding("UTF-8");
        messages.setFallbackToSystemLocale(false);
        return messages;
    }

    @ParameterizedTest
    @CsvSource({
        "en, Profile Completion Required, A verified email address is required.",
        "zh, 请完善个人资料, 请先设置并验证邮箱。",
        "es, Es necesario completar el perfil, Se requiere una dirección de correo electrónico verificada."
    })
    void shouldTranslateEmailRequirement(String language, String title, String detail) {
        var exchange = exchange(MockServerHttpRequest.get("/apis/api.console.halo.run/v1alpha1/users")
                .accept(MediaType.APPLICATION_JSON)
                .acceptLanguageAsLocales(Locale.forLanguageTag(language)));
        when(profileCompletionFlow.findNext(USERNAME))
                .thenReturn(Mono.just(new ProfileCompletionStep(
                        URI.create("/complete-profile"),
                        URI.create("email-not-set"),
                        "A verified email address is required.")));

        var body = filter.filter(exchange, chain)
                .contextWrite(ReactiveSecurityContextHolder.withAuthentication(authenticatedUser()))
                .then(Mono.defer(exchange.getResponse()::getBodyAsString))
                .block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(body)
                .contains("\"type\":\"email-not-set\"")
                .contains("\"title\":\"" + title + "\"")
                .contains("\"detail\":\"" + detail + "\"");
        verifyNoInteractions(chain, requestCache);
    }

    @Test
    void shouldRedirectToRequiredCompletionStep() {
        var exchange =
                MockServerWebExchange.from(MockServerHttpRequest.get("/uc").accept(MediaType.TEXT_HTML));
        when(profileCompletionFlow.findNext(USERNAME)).thenReturn(Mono.just(PHONE_STEP));
        when(requestCache.saveRequest(exchange)).thenReturn(Mono.empty());

        filter.filter(exchange, chain)
                .contextWrite(ReactiveSecurityContextHolder.withAuthentication(authenticatedUser()))
                .as(StepVerifier::create)
                .verifyComplete();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FOUND);
        assertThat(exchange.getResponse().getHeaders().getLocation()).isEqualTo(PHONE_STEP.location());
        verify(requestCache).saveRequest(exchange);
        verify(chain, never()).filter(exchange);
    }

    @Test
    void shouldPassWhenAuthenticationIsMissing() {
        var exchange = exchange(MockServerHttpRequest.get("/archives").accept(MediaType.TEXT_HTML));

        pass(exchange, null);

        verifyNoInteractions(profileCompletionFlow, requestCache);
    }

    @Test
    void shouldPassAnonymousAuthentication() {
        var authentication = new AnonymousAuthenticationToken(
                "key", "anonymous", List.of(new SimpleGrantedAuthority("ROLE_anonymous")));
        var exchange = exchange(MockServerHttpRequest.get("/archives").accept(MediaType.TEXT_HTML));

        pass(exchange, authentication);

        verifyNoInteractions(profileCompletionFlow, requestCache);
    }

    @Test
    void shouldPassWhenNoCompletionStepIsRequired() {
        var exchange = exchange(MockServerHttpRequest.get("/archives").accept(MediaType.TEXT_HTML));
        when(profileCompletionFlow.findNext(USERNAME)).thenReturn(Mono.empty());

        pass(exchange, authenticatedUser());

        verifyNoInteractions(requestCache);
    }

    @Test
    void shouldPassSuperRoleWithoutEvaluatingRequirements() {
        var authentication = UsernamePasswordAuthenticationToken.authenticated(
                USERNAME, "password", List.of(new SimpleGrantedAuthority("ROLE_super-role")));
        var exchange = exchange(MockServerHttpRequest.get("/archives").accept(MediaType.TEXT_HTML));

        pass(exchange, authentication);

        verifyNoInteractions(profileCompletionFlow, requestCache);
    }

    @Test
    void shouldNotResolveRawOAuth2SubjectAsHaloUsername() {
        var principal = new DefaultOAuth2User(List.of(), Map.of("sub", USERNAME), "sub");
        var authentication = new OAuth2AuthenticationToken(principal, List.of(), "github");
        var exchange = exchange(MockServerHttpRequest.get("/uc").accept(MediaType.TEXT_HTML));

        pass(exchange, authentication);

        verifyNoInteractions(profileCompletionFlow, requestCache);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "/oauth2/authorization/github",
                "/login/oauth2/register",
                "/signup",
                "/password-reset/email",
                "/password-reset/email/reset-token",
                "/logout",
                "/logout/impersonate",
                "/sudo",
                "/sudo/code",
                "/complete-profile",
                "/complete-profile/send-email-code",
                "/complete-profile/phone",
                "/complete-profile/phone/send-code",
                "/system/setup",
                "/favicon.ico"
            })
    void shouldPassExemptPath(String path) {
        var exchange = exchange(MockServerHttpRequest.get(path).accept(MediaType.TEXT_HTML));

        pass(exchange, authenticatedUser());

        verifyNoInteractions(profileCompletionFlow, requestCache);
    }

    @Test
    void shouldPassPasswordResetPost() {
        var exchange = exchange(
                MockServerHttpRequest.post("/password-reset/email/reset-token").accept(MediaType.TEXT_HTML));

        pass(exchange, authenticatedUser());

        verifyNoInteractions(profileCompletionFlow, requestCache);
    }

    @Test
    void shouldReturnStepSpecificProblemDetailForApiRequest() {
        var exchange = exchange(MockServerHttpRequest.get("/apis/api.console.halo.run/v1alpha1/users")
                .accept(MediaType.APPLICATION_JSON));
        when(profileCompletionFlow.findNext(USERNAME)).thenReturn(Mono.just(PHONE_STEP));

        var body = filter.filter(exchange, chain)
                .contextWrite(ReactiveSecurityContextHolder.withAuthentication(authenticatedUser()))
                .then(Mono.defer(exchange.getResponse()::getBodyAsString))
                .block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(exchange.getResponse().getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
        assertThat(body)
                .contains("\"type\":\"phone-not-set\"")
                .contains("\"detail\":\"A verified phone number is required.\"");
        verify(chain, never()).filter(any());
        verifyNoInteractions(requestCache);
    }

    @Test
    void shouldLeaveStaticResourceExclusionToSecurityChain() {
        var exchange = exchange(MockServerHttpRequest.method(HttpMethod.GET, "/ui-assets/app.js")
                .accept(MediaType.APPLICATION_JSON));
        when(profileCompletionFlow.findNext(USERNAME)).thenReturn(Mono.just(PHONE_STEP));

        filter.filter(exchange, chain)
                .contextWrite(ReactiveSecurityContextHolder.withAuthentication(authenticatedUser()))
                .as(StepVerifier::create)
                .verifyComplete();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verify(chain, never()).filter(any());
    }

    @Test
    void shouldPassWhenPolicyIsOff() {
        withPolicy(SystemSetting.IncompleteUserPolicy.off);
        var exchange = exchange(MockServerHttpRequest.get("/apis/api.console.halo.run/v1alpha1/users")
                .accept(MediaType.APPLICATION_JSON));

        pass(exchange, authenticatedUser());

        verifyNoInteractions(profileCompletionFlow, requestCache);
    }

    @Test
    void shouldPassReadOnlyRequestWhenPolicyIsReadOnly() {
        withPolicy(SystemSetting.IncompleteUserPolicy.readonly);
        var exchange = exchange(MockServerHttpRequest.get("/apis/api.console.halo.run/v1alpha1/users")
                .accept(MediaType.APPLICATION_JSON));

        pass(exchange, authenticatedUser());

        verifyNoInteractions(profileCompletionFlow, requestCache);
    }

    @Test
    void shouldRejectWriteRequestWhenPolicyIsReadOnly() {
        withPolicy(SystemSetting.IncompleteUserPolicy.readonly);
        var exchange = exchange(MockServerHttpRequest.post("/apis/api.console.halo.run/v1alpha1/posts")
                .accept(MediaType.TEXT_HTML));
        when(profileCompletionFlow.findNext(USERNAME)).thenReturn(Mono.just(EMAIL_STEP));

        var body = filter.filter(exchange, chain)
                .contextWrite(ReactiveSecurityContextHolder.withAuthentication(authenticatedUser()))
                .then(Mono.defer(exchange.getResponse()::getBodyAsString))
                .block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(body)
                .contains("\"type\":\"email-not-set\"")
                .contains("\"title\":\"Profile Verification Required\"")
                .contains("\"detail\":\"Verify your email address before performing this operation.\"");
        verify(chain, never()).filter(any());
        verifyNoInteractions(requestCache);
    }

    @ParameterizedTest
    @CsvSource({
        "en, Profile Verification Required, Verify your email address before performing this operation.",
        "zh, 需要完成验证, 请先验证邮箱后再执行此操作。",
        "es, Es necesario verificar el perfil, Verifica tu dirección de correo electrónico antes de realizar esta operación."
    })
    void shouldTranslateReadOnlyRequirement(String language, String title, String detail) {
        withPolicy(SystemSetting.IncompleteUserPolicy.readonly);
        var exchange = exchange(MockServerHttpRequest.post("/apis/api.console.halo.run/v1alpha1/posts")
                .accept(MediaType.APPLICATION_JSON)
                .acceptLanguageAsLocales(Locale.forLanguageTag(language)));
        when(profileCompletionFlow.findNext(USERNAME)).thenReturn(Mono.just(EMAIL_STEP));

        var body = filter.filter(exchange, chain)
                .contextWrite(ReactiveSecurityContextHolder.withAuthentication(authenticatedUser()))
                .then(Mono.defer(exchange.getResponse()::getBodyAsString))
                .block();

        assertThat(body).contains("\"title\":\"" + title + "\"").contains("\"detail\":\"" + detail + "\"");
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "/apis/uc.api.halo.run/v1alpha1/users/-/send-email-verification-code",
                "/apis/uc.api.halo.run/v1alpha1/users/-/verify-email",
                "/apis/api.console.halo.run/v1alpha1/users/-/send-email-verification-code",
                "/apis/api.console.halo.run/v1alpha1/users/-/verify-email"
            })
    void shouldPassVerificationRequestWhenPolicyIsReadOnly(String path) {
        withPolicy(SystemSetting.IncompleteUserPolicy.readonly);
        var exchange = exchange(MockServerHttpRequest.post(path).accept(MediaType.APPLICATION_JSON));

        pass(exchange, authenticatedUser());

        verifyNoInteractions(profileCompletionFlow, requestCache);
    }

    @Test
    void shouldPassRequirementExemptMatcherDuringProfileCompletion() {
        var customFlow = mock(ProfileCompletionFlow.class);
        when(customFlow.exemptMatcher())
                .thenReturn(Optional.of(ServerWebExchangeMatchers.pathMatchers(
                        HttpMethod.GET, "/apis/api.halo.run/v1alpha1/custom/directory")));
        when(customFlow.readOnlyAllowedPaths()).thenReturn(Set.of());
        var customFilter = new ProfileCompletionFilter(
                customFlow, systemConfigFetcher, requestCache, responseContext(), messageSource());
        clearInvocations(customFlow);
        var exchange = exchange(MockServerHttpRequest.get("/apis/api.halo.run/v1alpha1/custom/directory")
                .accept(MediaType.APPLICATION_JSON));
        when(chain.filter(exchange)).thenReturn(Mono.empty());

        customFilter
                .filter(exchange, chain)
                .contextWrite(ReactiveSecurityContextHolder.withAuthentication(authenticatedUser()))
                .as(StepVerifier::create)
                .verifyComplete();

        verify(chain).filter(exchange);
        verifyNoInteractions(customFlow, requestCache);
    }

    @Test
    void shouldPassSearchRequestWhenPolicyIsReadOnly() {
        withPolicy(SystemSetting.IncompleteUserPolicy.readonly);
        var exchange = exchange(MockServerHttpRequest.post(SEARCH_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON));

        pass(exchange, authenticatedUser());

        verifyNoInteractions(profileCompletionFlow, requestCache);
    }

    @Test
    void shouldRejectNonPostRequestToSearchPathWhenPolicyIsReadOnly() {
        withPolicy(SystemSetting.IncompleteUserPolicy.readonly);
        var exchange = exchange(MockServerHttpRequest.delete(SEARCH_PATH).accept(MediaType.APPLICATION_JSON));
        when(profileCompletionFlow.findNext(USERNAME)).thenReturn(Mono.just(EMAIL_STEP));

        filter.filter(exchange, chain)
                .contextWrite(ReactiveSecurityContextHolder.withAuthentication(authenticatedUser()))
                .as(StepVerifier::create)
                .verifyComplete();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verify(chain, never()).filter(any());
    }

    @Test
    void shouldRejectSearchRequestWhenPolicyIsBlocked() {
        withPolicy(SystemSetting.IncompleteUserPolicy.blocked);
        var exchange = exchange(MockServerHttpRequest.post(SEARCH_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON));
        when(profileCompletionFlow.findNext(USERNAME)).thenReturn(Mono.just(EMAIL_STEP));

        filter.filter(exchange, chain)
                .contextWrite(ReactiveSecurityContextHolder.withAuthentication(authenticatedUser()))
                .as(StepVerifier::create)
                .verifyComplete();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verify(chain, never()).filter(any());
    }

    @Test
    void shouldGateBearerTokenWhenPolicyIsBlocked() {
        var jwt = Jwt.withTokenValue("token")
                .header("alg", "none")
                .claim("sub", USERNAME)
                .build();
        var authentication =
                new JwtAuthenticationToken(jwt, List.of(new SimpleGrantedAuthority("ROLE_authenticated")), USERNAME);
        var exchange = exchange(MockServerHttpRequest.get("/apis/api.console.halo.run/v1alpha1/users")
                .accept(MediaType.APPLICATION_JSON));
        when(profileCompletionFlow.findNext(USERNAME)).thenReturn(Mono.just(EMAIL_STEP));

        filter.filter(exchange, chain)
                .contextWrite(ReactiveSecurityContextHolder.withAuthentication(authentication))
                .as(StepVerifier::create)
                .verifyComplete();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        verify(chain, never()).filter(any());
    }

    @Test
    void shouldInstallFilterAfterAnonymousAuthentication() {
        var http = mock(ServerHttpSecurity.class);

        new ProfileCompletionSecurityConfigurer(
                        profileCompletionFlow, systemConfigFetcher, requestCache, responseContext(), messageSource())
                .configure(http);

        verify(http)
                .addFilterAfter(
                        any(ProfileCompletionFilter.class), eq(SecurityWebFiltersOrder.ANONYMOUS_AUTHENTICATION));
    }

    @Test
    void shouldNotRegisterFilterAsGlobalWebFilter() {
        assertThat(AnnotatedElementUtils.hasAnnotation(ProfileCompletionFilter.class, Component.class))
                .isFalse();
    }

    private void pass(MockServerWebExchange exchange, Authentication authentication) {
        when(chain.filter(exchange)).thenReturn(Mono.empty());
        var result = filter.filter(exchange, chain);
        if (authentication != null) {
            result = result.contextWrite(ReactiveSecurityContextHolder.withAuthentication(authentication));
        }
        result.as(StepVerifier::create).verifyComplete();
        verify(chain).filter(exchange);
    }

    private static MockServerWebExchange exchange(MockServerHttpRequest.BaseBuilder<?> request) {
        return MockServerWebExchange.from(request);
    }

    private static UsernamePasswordAuthenticationToken authenticatedUser() {
        return UsernamePasswordAuthenticationToken.authenticated(
                USERNAME, "password", List.of(new SimpleGrantedAuthority("ROLE_authenticated")));
    }

    private static ServerResponse.Context responseContext() {
        var strategies = HandlerStrategies.withDefaults();
        return new ServerResponse.Context() {
            @Override
            public List<org.springframework.http.codec.HttpMessageWriter<?>> messageWriters() {
                return strategies.messageWriters();
            }

            @Override
            public List<org.springframework.web.reactive.result.view.ViewResolver> viewResolvers() {
                return strategies.viewResolvers();
            }
        };
    }
}
