package run.halo.app.infra.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.boot.web.server.ForwardedRequestHeaders.Naming;
import org.springframework.boot.web.server.autoconfigure.ForwardedHeaderStrategy;
import org.springframework.boot.web.server.autoconfigure.ServerProperties;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import reactor.core.publisher.Mono;
import reactor.netty.http.client.HttpClient;
import reactor.netty.http.server.HttpServer;
import run.halo.app.infra.properties.HaloProperties;

class ForwardedHeadersConfigurationTest {

    private final ForwardedHeadersConfiguration configuration = new ForwardedHeadersConfiguration();

    @Test
    void disablesForwardedHeadersWhenRfc7239NamingIsConfigured() {
        var serverProperties = serverProperties(ForwardedHeaderStrategy.WEB_SERVER, Naming.RFC_7239, false);
        var customizer = configuration.trustedProxyNettyServerCustomizer(
                new HaloProperties(), provider(serverProperties), new MockEnvironment());
        var server = customizer
                .apply(HttpServer.create().host("127.0.0.1").port(0).forwarded(true, false))
                .handle((req, res) -> {
                    String payload = req.scheme()
                            + "|"
                            + req.hostName()
                            + ":"
                            + req.hostPort()
                            + "|"
                            + req.remoteAddress().getAddress().getHostAddress();
                    return res.sendString(Mono.just(payload));
                })
                .bindNow();
        try {
            String body = HttpClient.create()
                    .headers(h -> {
                        h.add("Forwarded", "proto=https;host=evil.example;port=6666");
                        h.add("X-Forwarded-For", "203.0.113.10");
                        h.add("X-Forwarded-Host", "evil.example");
                    })
                    .get()
                    .uri("http://127.0.0.1:" + server.port() + "/test")
                    .responseContent()
                    .aggregate()
                    .asString()
                    .block();
            assertThat(body).isEqualTo("http|127.0.0.1:" + server.port() + "|127.0.0.1");
        } finally {
            server.disposeNow();
        }
    }

    @Test
    void disablesForwardedHeadersWhenPrefixIsEnabled() {
        var serverProperties = serverProperties(ForwardedHeaderStrategy.WEB_SERVER, Naming.X_FORWARDED, true);
        var customizer = configuration.trustedProxyNettyServerCustomizer(
                new HaloProperties(), provider(serverProperties), new MockEnvironment());
        var server = customizer
                .apply(HttpServer.create().host("127.0.0.1").port(0).forwarded(false, true))
                .handle((req, res) -> {
                    String payload = req.scheme()
                            + "|"
                            + req.hostName()
                            + ":"
                            + req.hostPort()
                            + "|"
                            + req.remoteAddress().getAddress().getHostAddress();
                    return res.sendString(Mono.just(payload));
                })
                .bindNow();
        try {
            String body = HttpClient.create()
                    .headers(h -> {
                        h.add("X-Forwarded-For", "203.0.113.10");
                        h.add("X-Forwarded-Proto", "https");
                        h.add("X-Forwarded-Host", "evil.example");
                        h.add("X-Forwarded-Port", "6666");
                    })
                    .get()
                    .uri("http://127.0.0.1:" + server.port() + "/test")
                    .responseContent()
                    .aggregate()
                    .asString()
                    .block();
            assertThat(body).isEqualTo("http|127.0.0.1:" + server.port() + "|127.0.0.1");
        } finally {
            server.disposeNow();
        }
    }

    @Test
    void appliesTrustedProxyHandlerForFrameworkStrategyAndReturnsRemoveOnlyTransformer() {
        var serverProperties = serverProperties(ForwardedHeaderStrategy.FRAMEWORK, Naming.X_FORWARDED, false);
        var haloProperties = new HaloProperties();
        var customizer = configuration.trustedProxyNettyServerCustomizer(
                haloProperties, provider(serverProperties), new MockEnvironment());
        var server = customizer
                .apply(HttpServer.create().host("127.0.0.1").port(0))
                .handle((req, res) -> {
                    String payload = req.scheme()
                            + "|"
                            + req.hostName()
                            + ":"
                            + req.hostPort()
                            + "|"
                            + req.remoteAddress().getAddress().getHostAddress();
                    return res.sendString(Mono.just(payload));
                })
                .bindNow();
        try {
            String body = HttpClient.create()
                    .headers(h -> {
                        h.add("X-Forwarded-For", "1.1.1.1, 203.0.113.251");
                        h.add("X-Forwarded-Proto", "https");
                        h.add("X-Forwarded-Host", "proxy.example");
                        h.add("X-Forwarded-Port", "6666");
                    })
                    .get()
                    .uri("http://127.0.0.1:" + server.port() + "/test")
                    .responseContent()
                    .aggregate()
                    .asString()
                    .block();
            assertThat(body).isEqualTo("https|proxy.example:6666|203.0.113.251");
        } finally {
            server.disposeNow();
        }

        haloProperties.getProxy().setTrustedProxies(List.of("198.51.100.0/24"));
        var untrustedCustomizer = configuration.trustedProxyNettyServerCustomizer(
                haloProperties, provider(serverProperties), new MockEnvironment());
        var untrustedServer = untrustedCustomizer
                .apply(HttpServer.create().host("127.0.0.1").port(0))
                .handle((req, res) -> {
                    String payload = req.scheme()
                            + "|"
                            + req.hostName()
                            + ":"
                            + req.hostPort()
                            + "|"
                            + req.remoteAddress().getAddress().getHostAddress();
                    return res.sendString(Mono.just(payload));
                })
                .bindNow();
        try {
            String body = HttpClient.create()
                    .headers(h -> {
                        h.add("X-Forwarded-For", "203.0.113.10");
                        h.add("X-Forwarded-Host", "evil.example");
                    })
                    .get()
                    .uri("http://127.0.0.1:" + untrustedServer.port() + "/test")
                    .responseContent()
                    .aggregate()
                    .asString()
                    .block();
            assertThat(body).isEqualTo("http|127.0.0.1:" + untrustedServer.port() + "|127.0.0.1");
        } finally {
            untrustedServer.disposeNow();
        }

        var transformer = configuration.haloForwardedHeaderTransformer(provider(serverProperties));
        assertThat(transformer.isRemoveOnly()).isTrue();
        var request = MockServerHttpRequest.get("http://127.0.0.1/test")
                .header("X-Forwarded-Host", "evil.example")
                .header("X-Forwarded-For", "203.0.113.10")
                .build();
        var transformed = transformer.apply(request);
        assertThat(transformed.getURI()).isEqualTo(request.getURI());
        assertThat(transformed.getHeaders().containsHeader("X-Forwarded-Host")).isFalse();
        assertThat(transformed.getHeaders().containsHeader("X-Forwarded-For")).isFalse();
    }

    @Test
    void returnsNoOpTransformerForWebServerStrategy() {
        var serverProperties = serverProperties(ForwardedHeaderStrategy.WEB_SERVER, Naming.X_FORWARDED, false);
        var transformer = configuration.haloForwardedHeaderTransformer(provider(serverProperties));

        assertThat(transformer.isRemoveOnly()).isFalse();
        var request = MockServerHttpRequest.get("http://127.0.0.1/test")
                .header("X-Forwarded-Host", "proxy.example")
                .build();
        var transformed = transformer.apply(request);
        assertThat(transformed.getURI()).isEqualTo(request.getURI());
        assertThat(transformed.getHeaders().containsHeader("X-Forwarded-Host")).isTrue();
    }

    private static ServerProperties serverProperties(
            ForwardedHeaderStrategy strategy, Naming naming, boolean usePrefix) {
        var serverProperties = new ServerProperties();
        var forwarded = serverProperties.getRequest().getHeader().getForwarded();
        forwarded.setStrategy(strategy);
        forwarded.setNaming(naming);
        forwarded.setUsePrefix(usePrefix);
        return serverProperties;
    }

    private static ObjectProvider<ServerProperties> provider(ServerProperties serverProperties) {
        var beanFactory = new StaticListableBeanFactory();
        beanFactory.addBean("serverProperties", serverProperties);
        return beanFactory.getBeanProvider(ServerProperties.class);
    }
}
