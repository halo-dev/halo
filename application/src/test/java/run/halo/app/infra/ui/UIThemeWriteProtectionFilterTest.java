package run.halo.app.infra.ui;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpMethod;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;
import run.halo.app.core.extension.UITheme;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.ReactiveExtensionClient;

@ExtendWith(MockitoExtension.class)
class UIThemeWriteProtectionFilterTest {

    @Mock
    ReactiveExtensionClient client;

    @Mock
    WebFilterChain chain;

    UIThemeWriteProtectionFilter filter;

    @BeforeEach
    void setUp() {
        filter = new UIThemeWriteProtectionFilter(client);
    }

    @Test
    void rejectsWriteToBuiltinTheme() {
        var exchange = exchange(HttpMethod.DELETE, "/apis/ui.halo.run/v1alpha1/uithemes/default");
        when(client.fetch(UITheme.class, "default")).thenReturn(Mono.just(theme(true)));

        assertThatThrownBy(() -> filter.filter(exchange, chain).block()).isInstanceOf(UIThemeProtectedException.class);

        verify(chain, never()).filter(exchange);
    }

    @Test
    void allowsWriteToCustomTheme() {
        var exchange = exchange(HttpMethod.PUT, "/apis/ui.halo.run/v1alpha1/uithemes/custom");
        when(client.fetch(UITheme.class, "custom")).thenReturn(Mono.just(theme(false)));
        when(chain.filter(exchange)).thenReturn(Mono.empty());

        filter.filter(exchange, chain).block();

        verify(chain).filter(exchange);
    }

    @Test
    void ignoresReadRequests() {
        var exchange = exchange(HttpMethod.GET, "/apis/ui.halo.run/v1alpha1/uithemes/default");
        when(chain.filter(exchange)).thenReturn(Mono.empty());

        filter.filter(exchange, chain).block();

        verify(client, never()).fetch(UITheme.class, "default");
        verify(chain).filter(exchange);
    }

    @Test
    void ignoresOtherExtensionPaths() {
        var exchange = exchange(HttpMethod.DELETE, "/apis/ui.halo.run/v1alpha1/uithemeoverrides/default");
        when(chain.filter(exchange)).thenReturn(Mono.empty());

        filter.filter(exchange, chain).block();

        verify(client, never()).fetch(UITheme.class, "default");
        verify(chain).filter(exchange);
    }

    private static MockServerWebExchange exchange(HttpMethod method, String path) {
        return MockServerWebExchange.from(
                MockServerHttpRequest.method(method, path).build());
    }

    private static UITheme theme(boolean builtin) {
        var theme = new UITheme();
        var metadata = new Metadata();
        metadata.setName("theme");
        metadata.setLabels(Map.of(UITheme.BUILTIN_LABEL, String.valueOf(builtin)));
        theme.setMetadata(metadata);
        return theme;
    }
}
