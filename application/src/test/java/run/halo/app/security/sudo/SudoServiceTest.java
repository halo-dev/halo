package run.halo.app.security.sudo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.AuthorityUtils;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ServerWebInputException;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import run.halo.app.core.extension.User;
import run.halo.app.core.user.service.UserService;
import run.halo.app.extension.Metadata;
import run.halo.app.infra.exception.AccessDeniedException;
import run.halo.app.infra.exception.RateLimitExceededException;
import run.halo.app.infra.exception.UserNotFoundException;
import run.halo.app.infra.properties.HaloProperties;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SudoServiceTest {

    @Mock
    UserService userService;

    @Mock
    RateLimiterRegistry rateLimiterRegistry;

    @Mock
    SudoVerificationProvider totpProvider;

    @Mock
    SudoVerificationProvider emailProvider;

    HaloProperties haloProperties;

    SudoService sudoService;

    Clock clock;

    @BeforeEach
    void setUp() {
        when(totpProvider.method()).thenReturn("totp");
        when(emailProvider.method()).thenReturn("email");
        when(rateLimiterRegistry.rateLimiter(anyString(), anyString()))
                .thenAnswer(invocation -> RateLimiter.ofDefaults(invocation.getArgument(0)));
        haloProperties = new HaloProperties();
        sudoService =
                new SudoService(List.of(totpProvider, emailProvider), userService, rateLimiterRegistry, haloProperties);
        clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);
        sudoService.setClock(clock);
    }

    @Test
    void shouldListSupportedMethods() {
        var user = user(true, true);
        when(userService.getUser("alice")).thenReturn(Mono.just(user));
        when(totpProvider.supports(user)).thenReturn(Mono.just(true));
        when(totpProvider.canSendCode()).thenReturn(false);
        when(emailProvider.supports(user)).thenReturn(Mono.just(true));
        when(emailProvider.canSendCode()).thenReturn(true);
        when(emailProvider.maskedTarget(user)).thenReturn("a***@example.com");

        StepVerifier.create(sudoService.availableMethods("alice"))
                .assertNext(methods -> {
                    assertThat(methods).extracting(SudoMethod::name).containsExactly("totp", "email");
                    assertThat(methods.get(1).maskedTarget()).isEqualTo("a***@example.com");
                })
                .verifyComplete();
    }

    @Test
    void shouldRejectConfirmForUnsupportedMethodWithoutCallingVerify() {
        var user = user(true, false);
        when(userService.getUser("alice")).thenReturn(Mono.just(user));
        when(totpProvider.supports(user)).thenReturn(Mono.just(true));
        when(emailProvider.supports(user)).thenReturn(Mono.just(false));

        var exchange = exchange();
        StepVerifier.create(sudoService
                        .confirm("email", "123456", exchange)
                        .contextWrite(ReactiveSecurityContextHolder.withAuthentication(sessionAuth())))
                .expectError(ServerWebInputException.class)
                .verify();

        verify(emailProvider, never()).verify(user, "123456");
        verify(totpProvider, never()).verify(user, "123456");
    }

    @Test
    void shouldActivateSessionAfterSuccessfulConfirm() {
        var user = user(true, false);
        when(userService.getUser("alice")).thenReturn(Mono.just(user));
        when(totpProvider.supports(user)).thenReturn(Mono.just(true));
        when(totpProvider.verify(user, "123456")).thenReturn(Mono.empty());

        var exchange = exchange();
        StepVerifier.create(sudoService
                        .confirm("totp", "123456", exchange)
                        .contextWrite(ReactiveSecurityContextHolder.withAuthentication(sessionAuth())))
                .verifyComplete();

        StepVerifier.create(sudoService.isActive(exchange, "alice"))
                .expectNext(true)
                .verifyComplete();
        assertThat(exchange.getSession().block().getAttributes())
                .containsEntry(SudoService.SESSION_USERNAME_ATTRIBUTE, "alice")
                .containsEntry(
                        SudoService.SESSION_ATTRIBUTE,
                        clock.instant().plus(SudoService.SUDO_TTL).toEpochMilli());
    }

    @Test
    void shouldAllowConfirmedUserWithinWindow() {
        var user = user(true, false);
        when(userService.getUser("alice")).thenReturn(Mono.just(user));
        when(totpProvider.supports(user)).thenReturn(Mono.just(true));
        when(totpProvider.verify(user, "123456")).thenReturn(Mono.empty());

        var exchange = exchange();
        StepVerifier.create(sudoService
                        .confirm("totp", "123456", exchange)
                        .contextWrite(ReactiveSecurityContextHolder.withAuthentication(sessionAuth())))
                .verifyComplete();

        StepVerifier.create(sudoService.requireSudo(exchange, "alice")).verifyComplete();
        verify(userService, times(1)).getUser("alice");
    }

    @Test
    void shouldRequireSudoForAnotherUserInSameSession() {
        var alice = user("alice", true, false);
        var bob = user("bob", true, false);
        when(userService.getUser("alice")).thenReturn(Mono.just(alice));
        when(userService.getUser("bob")).thenReturn(Mono.just(bob));
        when(totpProvider.supports(alice)).thenReturn(Mono.just(true));
        when(totpProvider.supports(bob)).thenReturn(Mono.just(true));
        when(emailProvider.supports(alice)).thenReturn(Mono.just(false));
        when(emailProvider.supports(bob)).thenReturn(Mono.just(false));
        when(totpProvider.canSendCode()).thenReturn(false);
        when(totpProvider.verify(alice, "123456")).thenReturn(Mono.empty());

        var exchange = exchange();
        StepVerifier.create(sudoService
                        .confirm("totp", "123456", exchange)
                        .contextWrite(ReactiveSecurityContextHolder.withAuthentication(sessionAuth("alice"))))
                .verifyComplete();

        StepVerifier.create(sudoService.requireSudo(exchange, "bob"))
                .expectError(SudoRequiredException.class)
                .verify();
        StepVerifier.create(sudoService
                        .status(exchange)
                        .contextWrite(ReactiveSecurityContextHolder.withAuthentication(sessionAuth("bob"))))
                .assertNext(status -> assertThat(status.active()).isFalse())
                .verifyComplete();
        StepVerifier.create(sudoService.isActive(exchange, "alice"))
                .expectNext(true)
                .verifyComplete();
    }

    @Test
    void shouldNotTreatSessionWithoutUsernameAsActive() {
        var exchange = exchange();
        exchange.getSession()
                .block()
                .getAttributes()
                .put(
                        SudoService.SESSION_ATTRIBUTE,
                        clock.instant().plusSeconds(60).toEpochMilli());

        StepVerifier.create(sudoService.isActive(exchange, "alice"))
                .expectNext(false)
                .verifyComplete();
    }

    @Test
    void shouldNotActivateWhenVerifyFails() {
        var user = user(true, false);
        when(userService.getUser("alice")).thenReturn(Mono.just(user));
        when(totpProvider.supports(user)).thenReturn(Mono.just(true));
        when(totpProvider.verify(user, "000000")).thenReturn(Mono.error(SudoVerificationFailedException::new));

        var exchange = exchange();
        StepVerifier.create(sudoService
                        .confirm("totp", "000000", exchange)
                        .contextWrite(ReactiveSecurityContextHolder.withAuthentication(sessionAuth())))
                .expectError(SudoVerificationFailedException.class)
                .verify();

        StepVerifier.create(sudoService.isActive(exchange, "alice"))
                .expectNext(false)
                .verifyComplete();
    }

    @Test
    void shouldRejectJwtForSudoApis() {
        StepVerifier.create(sudoService
                        .requireSessionAuthentication()
                        .contextWrite(ReactiveSecurityContextHolder.withAuthentication(jwtAuth())))
                .expectError(AccessDeniedException.class)
                .verify();
    }

    @Test
    void shouldSkipSudoWhenUserNotFound() {
        when(userService.getUser("alice")).thenReturn(Mono.error(new UserNotFoundException("alice")));
        StepVerifier.create(sudoService.requireSudo(exchange(), "alice")).verifyComplete();
    }

    @Test
    void shouldSkipSudoWhenNoMethodsAvailable() {
        var user = user(false, false);
        when(userService.getUser("alice")).thenReturn(Mono.just(user));
        when(totpProvider.supports(user)).thenReturn(Mono.just(false));
        when(emailProvider.supports(user)).thenReturn(Mono.just(false));

        StepVerifier.create(sudoService.requireSudo(exchange(), "alice")).verifyComplete();
    }

    @Test
    void shouldSkipSudoWhenDisabled() {
        haloProperties.getSecurity().getSudo().setDisabled(true);

        StepVerifier.create(sudoService.requireSudo(exchange(), "alice")).verifyComplete();

        verify(userService, never()).getUser(anyString());
    }

    @Test
    void shouldRequireSudoByDefault() {
        var user = user(true, false);
        when(userService.getUser("alice")).thenReturn(Mono.just(user));
        when(totpProvider.supports(user)).thenReturn(Mono.just(true));
        when(totpProvider.canSendCode()).thenReturn(false);
        when(emailProvider.supports(user)).thenReturn(Mono.just(false));

        var defaultService = new SudoService(
                List.of(totpProvider, emailProvider), userService, rateLimiterRegistry, new HaloProperties());

        StepVerifier.create(defaultService.requireSudo(exchange(), "alice"))
                .expectError(SudoRequiredException.class)
                .verify();
    }

    @Test
    void shouldRequireSudoWhenMethodsExistAndWindowExpired() {
        var user = user(true, false);
        when(userService.getUser("alice")).thenReturn(Mono.just(user));
        when(totpProvider.supports(user)).thenReturn(Mono.just(true));
        when(totpProvider.canSendCode()).thenReturn(false);
        when(emailProvider.supports(user)).thenReturn(Mono.just(false));

        StepVerifier.create(sudoService.requireSudo(exchange(), "alice"))
                .expectError(SudoRequiredException.class)
                .verify();
    }

    @Test
    void shouldRateLimitSendCode() {
        stubExhaustedRateLimiter("send-sudo-code-alice", "send-sudo-code");

        StepVerifier.create(sudoService
                        .sendCode("email")
                        .contextWrite(ReactiveSecurityContextHolder.withAuthentication(sessionAuth())))
                .expectError(RateLimitExceededException.class)
                .verify();

        verify(userService, never()).getUser(anyString());
        verify(emailProvider, never()).sendCode(any());
    }

    @Test
    void shouldRateLimitConfirm() {
        stubExhaustedRateLimiter("sudo-confirm-alice", "sudo-confirm");

        StepVerifier.create(sudoService
                        .confirm("totp", "123456", exchange())
                        .contextWrite(ReactiveSecurityContextHolder.withAuthentication(sessionAuth())))
                .expectError(RateLimitExceededException.class)
                .verify();

        verify(userService, never()).getUser(anyString());
        verify(totpProvider, never()).verify(any(), anyString());
    }

    @Test
    void extraProviderBeanShouldAppearInMethods() {
        var extra = mock(SudoVerificationProvider.class);
        when(extra.method()).thenReturn("phone");
        when(extra.canSendCode()).thenReturn(true);
        sudoService = new SudoService(
                List.of(totpProvider, emailProvider, extra), userService, rateLimiterRegistry, haloProperties);
        sudoService.setClock(clock);

        var user = user(false, false);
        when(userService.getUser("alice")).thenReturn(Mono.just(user));
        when(totpProvider.supports(user)).thenReturn(Mono.just(false));
        when(emailProvider.supports(user)).thenReturn(Mono.just(false));
        when(extra.supports(user)).thenReturn(Mono.just(true));
        when(extra.maskedTarget(user)).thenReturn("138****8000");

        StepVerifier.create(sudoService.availableMethods("alice"))
                .assertNext(methods ->
                        assertThat(methods).extracting(SudoMethod::name).containsExactly("phone"))
                .verifyComplete();
    }

    private void stubExhaustedRateLimiter(String key, String configName) {
        var rateLimiter = RateLimiter.of(
                key,
                RateLimiterConfig.custom()
                        .limitForPeriod(1)
                        .limitRefreshPeriod(Duration.ofMinutes(1))
                        .timeoutDuration(Duration.ZERO)
                        .build());
        assertThat(rateLimiter.acquirePermission()).isTrue();
        when(rateLimiterRegistry.rateLimiter(key, configName)).thenReturn(rateLimiter);
    }

    private static UsernamePasswordAuthenticationToken sessionAuth() {
        return sessionAuth("alice");
    }

    private static UsernamePasswordAuthenticationToken sessionAuth(String username) {
        return UsernamePasswordAuthenticationToken.authenticated(
                username, "n/a", AuthorityUtils.createAuthorityList("ROLE_authenticated"));
    }

    private static JwtAuthenticationToken jwtAuth() {
        var jwt = Jwt.withTokenValue("token")
                .header("alg", "none")
                .subject("alice")
                .build();
        return new JwtAuthenticationToken(jwt);
    }

    private static MockServerWebExchange exchange() {
        return MockServerWebExchange.from(MockServerHttpRequest.get("/"));
    }

    private static User user(boolean totp, boolean email) {
        return user("alice", totp, email);
    }

    private static User user(String username, boolean totp, boolean email) {
        var user = new User();
        user.setMetadata(new Metadata());
        user.getMetadata().setName(username);
        if (totp) {
            user.getSpec().setTotpEncryptedSecret("secret");
        }
        user.getSpec().setEmailVerified(email);
        user.getSpec().setEmail(email ? username + "@example.com" : null);
        return user;
    }
}
