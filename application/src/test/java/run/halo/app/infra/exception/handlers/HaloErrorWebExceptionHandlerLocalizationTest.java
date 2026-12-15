package run.halo.app.infra.exception.handlers;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.web.ErrorProperties;
import org.springframework.boot.autoconfigure.web.WebProperties;
import org.springframework.context.support.StaticApplicationContext;
import org.springframework.context.support.StaticMessageSource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerCodecConfigurer;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.reactive.result.view.View;
import org.springframework.web.reactive.result.view.ViewResolver;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import run.halo.app.localization.LocalizationContext;
import run.halo.app.localization.LocalizationScope;
import run.halo.app.theme.ThemeContext;
import run.halo.app.theme.ThemeResolver;
import run.halo.app.theme.engine.ThemeTemplateAvailabilityProvider;

class HaloErrorWebExceptionHandlerLocalizationTest {

    @Test
    void handleRestoresLocalizationContextForErrorViewRendering() {
        var themeResolver = mock(ThemeResolver.class);
        var availabilityProvider = mock(ThemeTemplateAvailabilityProvider.class);
        var theme = ThemeContext.builder()
                .name("default")
                .path(Path.of("/themes/default"))
                .active(true)
                .build();
        var exchange = MockServerWebExchange.from(MockServerHttpRequest.get("/missing")
                .accept(MediaType.TEXT_HTML)
                .build());
        var locale = new LocalizationContext(Locale.CHINESE, Locale.ENGLISH, List.of(), LocalizationScope.PUBLIC_PAGE);
        exchange.getAttributes().put(LocalizationContext.EXCHANGE_ATTRIBUTE, locale);
        when(themeResolver.getTheme(exchange)).thenReturn(Mono.just(theme));
        when(availabilityProvider.isTemplateAvailable(theme, "error/404")).thenReturn(true);

        var applicationContext = new StaticApplicationContext();
        applicationContext.getBeanFactory().registerSingleton("themeResolver", themeResolver);
        applicationContext
                .getBeanFactory()
                .registerSingleton("themeTemplateAvailabilityProvider", availabilityProvider);
        applicationContext.refresh();

        var received = new AtomicReference<LocalizationContext>();
        ViewResolver viewResolver = (viewName, viewLocale) -> Mono.just(new View() {
            @Override
            public Mono<Void> render(Map<String, ?> model, MediaType contentType, ServerWebExchange renderExchange) {
                return LocalizationContext.current().doOnNext(received::set).then();
            }
        });

        var errorAttributes = new ProblemDetailErrorAttributes(new StaticMessageSource());
        var handler = new HaloErrorWebExceptionHandler(
                errorAttributes, new WebProperties.Resources(), new ErrorProperties(), applicationContext);
        handler.setMessageWriters(ServerCodecConfigurer.create().getWriters());
        handler.setMessageReaders(ServerCodecConfigurer.create().getReaders());
        handler.setViewResolvers(List.of(viewResolver));

        handler.handle(exchange, new ResponseStatusException(HttpStatus.NOT_FOUND))
                .block();

        assertThat(received.get()).isEqualTo(locale);
    }
}
