package run.halo.app.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.session.DefaultWebSessionManager;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class HaloServerRequestCacheTest {

    private static final String SAVED_REQUEST_ATTR = "SPRING_SECURITY_SAVED_REQUEST";

    HaloServerRequestCache requestCache;

    @BeforeEach
    void setUp() {
        requestCache = new HaloServerRequestCache();
    }

    @Test
    void shouldNotSaveIfPageNotCacheable() {
        var mockExchange = MockServerWebExchange.from(MockServerHttpRequest.get("/login"));
        requestCache
                .saveRequest(mockExchange)
                .then(requestCache.getRedirectUri(mockExchange))
                .as(StepVerifier::create)
                .verifyComplete();
    }

    @Test
    void shouldSaveIfPageCacheable() {
        var mockExchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/archives").queryParam("q", "v").accept(MediaType.TEXT_HTML));
        requestCache
                .saveRequest(mockExchange)
                .then(requestCache.getRedirectUri(mockExchange))
                .as(StepVerifier::create)
                .expectNext(URI.create("/archives?q=v"))
                .verifyComplete();
    }

    @Test
    void shouldSaveIfRedirectUriPresent() {
        var mockExchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/login").queryParam("redirect_uri", "/halo?q=v#fragment"));
        requestCache
                .saveRequest(mockExchange)
                .then(requestCache.getRedirectUri(mockExchange))
                .as(StepVerifier::create)
                .expectNext(URI.create("/halo?q=v#fragment"))
                .verifyComplete();
    }

    @ParameterizedTest
    @CsvSource({
        "/halo, /halo",
        "/halo?q=v#fragment, /halo?q=v#fragment",
        "/console/posts?page=2#section, /console/posts?page=2#section",
        "/docs/100%2525.png, /docs/100%2525.png"
    })
    void shouldSaveSafeRedirectUri(String redirectUri, String expected) {
        var mockExchange =
                MockServerWebExchange.from(MockServerHttpRequest.get("/login").queryParam("redirect_uri", redirectUri));
        requestCache
                .saveRequest(mockExchange)
                .then(requestCache.getRedirectUri(mockExchange))
                .as(StepVerifier::create)
                .expectNext(URI.create(expected))
                .verifyComplete();
    }

    @Test
    void shouldNormalizeSameSiteAbsoluteRedirectUri() {
        var mockExchange = MockServerWebExchange.from(MockServerHttpRequest.get("https://halo.example/login")
                .queryParam("redirect_uri", "https://halo.example/console/posts?page=2#section"));
        requestCache
                .saveRequest(mockExchange)
                .then(requestCache.getRedirectUri(mockExchange))
                .as(StepVerifier::create)
                .expectNext(URI.create("/console/posts?page=2#section"))
                .verifyComplete();
    }

    @Test
    void shouldStripContextPathFromRedirectUri() {
        var mockExchange = MockServerWebExchange.from(MockServerHttpRequest.get("/context/login")
                .contextPath("/context")
                .queryParam("redirect_uri", "/context/console?q=v#fragment"));
        requestCache
                .saveRequest(mockExchange)
                .then(requestCache.getRedirectUri(mockExchange))
                .as(StepVerifier::create)
                .expectNext(URI.create("/console?q=v#fragment"))
                .verifyComplete();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "https://halo.example//attacker.example/path",
                "https://halo.example///attacker.example/path",
                "https://halo.example/\\attacker.example/path",
                "//attacker.example",
                "//attacker.example/path",
                "///attacker.example/path",
                "////attacker.example/path",
                "/\\attacker.example/path",
                "\\/attacker.example/path",
                "\\\\attacker.example\\path",
                "/%5Cattacker.example/path",
                "/%252F%252Fattacker.example/path",
                "https://halo.example/%252F%252Fattacker.example/path",
                "%20%2F%2Fattacker.example/path",
                "%09%2F%2Fattacker.example/path",
                "https%3A%2F%2Fattacker.example/path",
                "https://attacker.example/console",
                "javascript:alert(1)",
                "https://halo.example"
            })
    void shouldRejectUnsafeRedirectUri(String redirectUri) {
        var mockExchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("https://halo.example/login").queryParam("redirect_uri", redirectUri));
        requestCache.saveRequest(mockExchange).block();
        var session = mockExchange.getSession().block();
        assertThat(session).isNotNull();
        assertThat(session.getAttributes()).doesNotContainKey(SAVED_REQUEST_ATTR);
    }

    @Test
    void shouldFallbackToCurrentRequestIfRedirectUriIsUnsafe() {
        var mockExchange = MockServerWebExchange.from(MockServerHttpRequest.get("/archives")
                .accept(MediaType.TEXT_HTML)
                .queryParam("redirect_uri", "//attacker.example"));
        requestCache
                .saveRequest(mockExchange)
                .then(requestCache.getRedirectUri(mockExchange))
                .as(StepVerifier::create)
                .expectNext(URI.create("/archives?redirect_uri=//attacker.example"))
                .verifyComplete();
    }

    @Test
    void shouldIgnoreUnsafeStoredRedirectUri() {
        var mockExchange = MockServerWebExchange.from(MockServerHttpRequest.get("https://halo.example/login"));
        var session = mockExchange.getSession().block();
        assertThat(session).isNotNull();
        session.getAttributes().put(SAVED_REQUEST_ATTR, "//attacker.example/path");
        StepVerifier.create(requestCache.getRedirectUri(mockExchange)).verifyComplete();
    }

    @Test
    void shouldNormalizeUriInApplication() {
        var request = MockServerHttpRequest.get("https://halo.example/login").build();
        Assertions.assertNull(HaloServerRequestCache.uriInApplication(
                request, URI.create("https://halo.example//attacker.example/path")));
        Assertions.assertNull(HaloServerRequestCache.uriInApplication(request, URI.create("//attacker.example")));
        Assertions.assertEquals(
                "/halo?q=v#fragment",
                HaloServerRequestCache.uriInApplication(request, URI.create("https://halo.example/halo?q=v#fragment")));
    }

    @Test
    void shouldRemoveIfRedirectUriFound() {
        var sessionManager = new DefaultWebSessionManager();
        var mockExchange = MockServerWebExchange.builder(
                        MockServerHttpRequest.get("/login").queryParam("redirect_uri", "/halo"))
                .sessionManager(sessionManager)
                .build();
        var removeExchange = mockExchange
                .mutate()
                .request(builder -> builder.uri(URI.create("/halo")))
                .build();
        requestCache
                .saveRequest(mockExchange)
                .then(Mono.defer(() -> requestCache.removeMatchingRequest(removeExchange)))
                .as(StepVerifier::create)
                .assertNext(request -> {
                    Assertions.assertEquals(URI.create("/halo"), request.getURI());
                })
                .verifyComplete();
    }

    @Test
    void shouldRemoveIfRedirectUriFoundAndContainsFragment() {
        var sessionManager = new DefaultWebSessionManager();
        var mockExchange = MockServerWebExchange.builder(
                        MockServerHttpRequest.get("/login").queryParam("redirect_uri", "/halo#fragment"))
                .sessionManager(sessionManager)
                .build();
        var removeExchange = mockExchange
                .mutate()
                .request(builder -> builder.uri(URI.create("/halo")))
                .build();
        requestCache
                .saveRequest(mockExchange)
                .then(Mono.defer(() -> requestCache.removeMatchingRequest(removeExchange)))
                .as(StepVerifier::create)
                .assertNext(request -> {
                    Assertions.assertEquals(URI.create("/halo"), request.getURI());
                })
                .verifyComplete();
    }

    @Test
    void shouldRemoveIfRedirectUriFoundAndContainsFragmentWithAbsoluteRequestUri() {
        var sessionManager = new DefaultWebSessionManager();
        var mockExchange = MockServerWebExchange.builder(MockServerHttpRequest.get("https://halo.example/login")
                        .queryParam("redirect_uri", "/halo#fragment"))
                .sessionManager(sessionManager)
                .build();
        var removeExchange = mockExchange
                .mutate()
                .request(builder -> builder.uri(URI.create("https://halo.example/halo")))
                .build();
        requestCache
                .saveRequest(mockExchange)
                .then(Mono.defer(() -> requestCache.removeMatchingRequest(removeExchange)))
                .as(StepVerifier::create)
                .assertNext(request -> {
                    Assertions.assertEquals(URI.create("https://halo.example/halo"), request.getURI());
                })
                .verifyComplete();
    }
}
