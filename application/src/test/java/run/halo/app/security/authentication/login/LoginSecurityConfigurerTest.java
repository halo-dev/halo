package run.halo.app.security.authentication.login;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import io.micrometer.observation.ObservationRegistry;
import java.net.URLEncoder;
import java.util.Base64;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.MessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.config.web.server.SecurityWebFiltersOrder;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.server.authentication.AuthenticationWebFilter;
import org.springframework.security.web.server.context.ServerSecurityContextRepository;
import org.springframework.web.reactive.function.server.ServerResponse;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import run.halo.app.core.extension.User;
import run.halo.app.core.user.service.RoleService;
import run.halo.app.core.user.service.UserService;
import run.halo.app.extension.Metadata;
import run.halo.app.plugin.extensionpoint.ExtensionGetter;
import run.halo.app.security.DefaultUserDetailService;
import run.halo.app.security.HaloUserDetails;
import run.halo.app.security.LoginHandlerEnhancer;
import run.halo.app.security.LoginParameterRequestCache;
import run.halo.app.security.SecurityConstant;
import run.halo.app.security.authentication.CryptoService;
import run.halo.app.security.authentication.twofactor.TwoFactorAuthentication;

@ExtendWith(MockitoExtension.class)
class LoginSecurityConfigurerTest {

    private static final String RAW_PASSWORD = "correct-password";

    private static final String OLD_ENCODED_PASSWORD = "old-encoded-password";

    private static final String NEW_ENCODED_PASSWORD = "new-encoded-password";

    @Mock
    UserService userService;

    @Mock
    RoleService roleService;

    @Mock
    PasswordEncoder passwordEncoder;

    @Mock
    ServerSecurityContextRepository securityContextRepository;

    @Mock
    CryptoService cryptoService;

    @Mock
    ExtensionGetter extensionGetter;

    @Mock
    ServerResponse.Context serverResponseContext;

    @Mock
    MessageSource messageSource;

    @Mock
    RateLimiterRegistry rateLimiterRegistry;

    @Mock
    LoginHandlerEnhancer loginHandlerEnhancer;

    @Mock
    LoginParameterRequestCache parameterRequestCache;

    @Mock
    WebFilterChain chain;

    AuthenticationWebFilter loginFilter;

    @BeforeEach
    void setUp() {
        var userDetailsService = new DefaultUserDetailService(userService, roleService);
        var configurer = new LoginSecurityConfigurer(
                ObservationRegistry.NOOP,
                userDetailsService,
                userDetailsService,
                userService,
                passwordEncoder,
                securityContextRepository,
                cryptoService,
                extensionGetter,
                serverResponseContext,
                messageSource,
                rateLimiterRegistry,
                loginHandlerEnhancer,
                parameterRequestCache);
        var http = mock(ServerHttpSecurity.class);
        configurer.configure(http);
        var filterCaptor = ArgumentCaptor.forClass(WebFilter.class);
        verify(http).addFilterAt(filterCaptor.capture(), eq(SecurityWebFiltersOrder.FORM_LOGIN));
        loginFilter = assertInstanceOf(AuthenticationWebFilter.class, filterCaptor.getValue());

        lenient()
                .when(rateLimiterRegistry.rateLimiter(anyString(), eq("authentication")))
                .thenAnswer(invocation -> RateLimiter.ofDefaults(invocation.getArgument(0)));
        lenient().when(cryptoService.decrypt(any())).thenReturn(Mono.just(RAW_PASSWORD.getBytes(UTF_8)));
        lenient().when(securityContextRepository.save(any(), any())).thenReturn(Mono.empty());
        lenient().when(chain.filter(any())).thenReturn(Mono.empty());
    }

    @Test
    void shouldRedirectToTotpChallengeWhenPasswordHashIsUpgraded() {
        var user = createUser(true);
        when(userService.getUser("faker")).thenReturn(Mono.just(user));
        when(roleService.getRolesByUsername("faker")).thenReturn(Flux.empty());
        when(userService.updatePassword("faker", NEW_ENCODED_PASSWORD)).thenReturn(Mono.just(user));
        when(passwordEncoder.matches(RAW_PASSWORD, OLD_ENCODED_PASSWORD)).thenReturn(true);
        when(passwordEncoder.upgradeEncoding(OLD_ENCODED_PASSWORD)).thenReturn(true);
        when(passwordEncoder.encode(RAW_PASSWORD)).thenReturn(NEW_ENCODED_PASSWORD);
        when(extensionGetter.getEnabledExtensions(UsernamePasswordAuthenticationManager.class))
                .thenReturn(Flux.empty());
        when(parameterRequestCache.saveParameter(any(), eq(SecurityConstant.REMEMBER_ME_PARAMETER_NAME)))
                .thenReturn(Mono.empty());

        var exchange = loginExchange();
        loginFilter.filter(exchange, chain).block();

        assertEquals(HttpStatus.FOUND, exchange.getResponse().getStatusCode());
        assertEquals(
                "/challenges/two-factor/totp",
                exchange.getResponse().getHeaders().getLocation().toString());

        var contextCaptor = ArgumentCaptor.forClass(SecurityContext.class);
        verify(securityContextRepository).save(eq(exchange), contextCaptor.capture());
        var authentication = contextCaptor.getValue().getAuthentication();
        assertInstanceOf(TwoFactorAuthentication.class, authentication);
        assertFalse(authentication.isAuthenticated());
        var principal = assertInstanceOf(HaloUserDetails.class, authentication.getPrincipal());
        assertTrue(principal.isTwoFactorAuthEnabled());
        assertEquals("encrypted-totp-secret", principal.getTotpEncryptedSecret());
        assertEquals(NEW_ENCODED_PASSWORD, principal.getPassword());

        verify(userService).updatePassword("faker", NEW_ENCODED_PASSWORD);
        verify(loginHandlerEnhancer, never()).onLoginSuccess(any(), any());
    }

    @Test
    void shouldStillRequireTotpWhenPasswordHashDoesNotNeedUpgrade() {
        var user = createUser(true);
        when(userService.getUser("faker")).thenReturn(Mono.just(user));
        when(roleService.getRolesByUsername("faker")).thenReturn(Flux.empty());
        when(passwordEncoder.matches(RAW_PASSWORD, OLD_ENCODED_PASSWORD)).thenReturn(true);
        when(passwordEncoder.upgradeEncoding(OLD_ENCODED_PASSWORD)).thenReturn(false);
        when(extensionGetter.getEnabledExtensions(UsernamePasswordAuthenticationManager.class))
                .thenReturn(Flux.empty());
        when(parameterRequestCache.saveParameter(any(), eq(SecurityConstant.REMEMBER_ME_PARAMETER_NAME)))
                .thenReturn(Mono.empty());

        var exchange = loginExchange();
        loginFilter.filter(exchange, chain).block();

        assertEquals(HttpStatus.FOUND, exchange.getResponse().getStatusCode());
        assertEquals(
                "/challenges/two-factor/totp",
                exchange.getResponse().getHeaders().getLocation().toString());
        verify(userService, never()).updatePassword(anyString(), anyString());
        verify(loginHandlerEnhancer, never()).onLoginSuccess(any(), any());
    }

    @Test
    void shouldCompleteLoginNormallyWithoutTwoFactor() {
        var user = createUser(false);
        when(userService.getUser("faker")).thenReturn(Mono.just(user));
        when(roleService.getRolesByUsername("faker")).thenReturn(Flux.empty());
        when(passwordEncoder.matches(RAW_PASSWORD, OLD_ENCODED_PASSWORD)).thenReturn(true);
        when(passwordEncoder.upgradeEncoding(OLD_ENCODED_PASSWORD)).thenReturn(false);
        when(extensionGetter.getEnabledExtensions(UsernamePasswordAuthenticationManager.class))
                .thenReturn(Flux.empty());
        when(loginHandlerEnhancer.onLoginSuccess(any(), any())).thenReturn(Mono.empty());

        var exchange = loginExchange();
        loginFilter.filter(exchange, chain).block();

        assertEquals(HttpStatus.FOUND, exchange.getResponse().getStatusCode());
        assertEquals("/uc", exchange.getResponse().getHeaders().getLocation().toString());

        var contextCaptor = ArgumentCaptor.forClass(SecurityContext.class);
        verify(securityContextRepository).save(eq(exchange), contextCaptor.capture());
        var authentication = contextCaptor.getValue().getAuthentication();
        assertTrue(authentication.isAuthenticated());
        assertFalse(authentication instanceof TwoFactorAuthentication);

        verify(loginHandlerEnhancer).onLoginSuccess(eq(exchange), eq(authentication));
        verify(userService, never()).updatePassword(anyString(), anyString());
    }

    private MockServerWebExchange loginExchange() {
        var encodedPassword = Base64.getEncoder().encodeToString(RAW_PASSWORD.getBytes(UTF_8));
        var body = SecurityConstant.USERNAME_PARAMETER_NAME + "=faker&"
                + SecurityConstant.PASSWORD_PARAMETER_NAME + "="
                + URLEncoder.encode(encodedPassword, UTF_8);
        return MockServerWebExchange.from(MockServerHttpRequest.post("/login")
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .body(body));
    }

    private User createUser(boolean twoFactorAuthEnabled) {
        var metadata = new Metadata();
        metadata.setName("faker");
        var spec = new User.UserSpec();
        spec.setPassword(OLD_ENCODED_PASSWORD);
        spec.setTwoFactorAuthEnabled(twoFactorAuthEnabled);
        spec.setTotpEncryptedSecret("encrypted-totp-secret");
        var user = new User();
        user.setMetadata(metadata);
        user.setSpec(spec);
        return user;
    }
}
