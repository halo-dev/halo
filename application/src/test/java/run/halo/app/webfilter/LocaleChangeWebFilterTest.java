package run.halo.app.webfilter;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpCookie;
import org.springframework.http.MediaType;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;
import run.halo.app.infra.webfilter.LocaleChangeWebFilter;
import run.halo.app.localization.LocalizationContext;
import run.halo.app.localization.LocalizationScope;
import run.halo.app.theme.ThemeLocaleContextResolver;

class LocaleChangeWebFilterTest {

    LocaleChangeWebFilter filter;

    @BeforeEach
    void setUp() {
        var themeLocaleContextResolver = new ThemeLocaleContextResolver();
        filter = new LocaleChangeWebFilter(themeLocaleContextResolver);
    }

    @Test
    void shouldRespondLanguageCookie() {
        WebFilterChain webFilterChain = filterExchange -> {
            var languageCookie = filterExchange.getResponse().getCookies().getFirst("language");
            assertNotNull(languageCookie);
            assertEquals("zh-CN", languageCookie.getValue());
            return Mono.empty();
        };
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/home")
                .accept(MediaType.TEXT_HTML)
                .queryParam("language", "zh-CN")
                .build());
        this.filter.filter(exchange, webFilterChain).block();
    }

    @Test
    void shouldNotRespondLanguageCookieIfChanged() {
        WebFilterChain webFilterChain = filterExchange -> {
            var languageCookie = filterExchange.getResponse().getCookies().getFirst("language");
            assertNotNull(languageCookie);
            assertEquals("zh-CN", languageCookie.getValue());
            return Mono.empty();
        };
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/home")
                .accept(MediaType.TEXT_HTML)
                .cookie(new HttpCookie("language", "zh-HK"))
                .queryParam("language", "zh-CN")
                .build());
        this.filter.filter(exchange, webFilterChain).block();
    }

    @Test
    void shouldNotRespondLanguageCookieIfNotChanged() {
        WebFilterChain webFilterChain = filterExchange -> {
            var languageCookie = filterExchange.getResponse().getCookies().getFirst("language");
            assertNull(languageCookie);
            return Mono.empty();
        };
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/home")
                .accept(MediaType.TEXT_HTML)
                .cookie(new HttpCookie("language", "zh-CN"))
                .queryParam("language", "zh-CN")
                .build());
        this.filter.filter(exchange, webFilterChain).block();
    }

    @Test
    void shouldNotRespondLanguageCookieWithUndeterminedLanguageTag() {
        WebFilterChain webFilterChain = filterExchange -> {
            var languageCookie = filterExchange.getResponse().getCookies().getFirst("language");
            assertNull(languageCookie);
            return Mono.empty();
        };
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/home")
                .accept(MediaType.TEXT_HTML)
                .queryParam("language", "invalid_language_tag")
                .build());
        this.filter.filter(exchange, webFilterChain).block();
    }

    @ParameterizedTest
    @MethodSource("provideInvalidRequest")
    void shouldNotRespondLanguageCookieIfRequestNotMatch(MockServerHttpRequest mockRequest) {
        WebFilterChain webFilterChain = filterExchange -> {
            var languageCookie = filterExchange.getResponse().getCookies().getFirst("language");
            assertNull(languageCookie);
            return Mono.empty();
        };
        var exchange = MockServerWebExchange.from(mockRequest);
        this.filter.filter(exchange, webFilterChain).block();
    }

    @Test
    void shouldRunAfterAdditionalWebFilterChainProxyAndHonorExchangeLocalizationContext() {
        var order = AnnotationUtils.findAnnotation(LocaleChangeWebFilter.class, Order.class);
        assertNotNull(order);
        assertTrue(order.value() > -101);

        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/archives/hello")
                .accept(MediaType.TEXT_HTML)
                .cookie(new HttpCookie("language", "zh-CN"))
                .build());
        exchange.getAttributes()
                .put(
                        LocalizationContext.EXCHANGE_ATTRIBUTE,
                        new LocalizationContext(
                                Locale.CHINA, Locale.ENGLISH, List.of(), LocalizationScope.PUBLIC_PAGE));
        WebFilterChain webFilterChain = filterExchange -> {
            var languageCookie = filterExchange.getResponse().getCookies().getFirst("language");
            assertNotNull(languageCookie);
            assertEquals("en", languageCookie.getValue());
            return Mono.empty();
        };
        this.filter.filter(exchange, webFilterChain).block();
    }

    static Stream<MockServerHttpRequest> provideInvalidRequest() {
        return Stream.of(
                MockServerHttpRequest.get("/home")
                        .accept(MediaType.ALL)
                        .queryParam("language", "zh-CN")
                        .build(),
                MockServerHttpRequest.get("/home")
                        .accept(MediaType.APPLICATION_JSON)
                        .queryParam("language", "zh-CN")
                        .build(),
                MockServerHttpRequest.post("/home")
                        .accept(MediaType.TEXT_HTML)
                        .queryParam("language", "zh-CN")
                        .build(),
                MockServerHttpRequest.get("/home").accept(MediaType.TEXT_HTML).build());
    }
}
