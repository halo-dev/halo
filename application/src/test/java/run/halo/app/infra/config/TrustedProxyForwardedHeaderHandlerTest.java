package run.halo.app.infra.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.common.net.InetAddresses;
import io.netty.handler.codec.http.DefaultHttpHeaders;
import java.util.List;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.netty.http.client.HttpClient;
import reactor.netty.http.server.HttpServer;
import run.halo.app.infra.properties.ProxyProperties;
import run.halo.app.infra.utils.TrustedProxyMatcher;

class TrustedProxyForwardedHeaderHandlerTest {

    @Test
    void resolvesXForwardedForFromRightToLeftIgnoringSpoofedLeftEntry() {
        var matcher = new TrustedProxyMatcher(ProxyProperties.DEFAULT_TRUSTED_PROXIES);
        var handler = new TrustedProxyForwardedHeaderHandler(matcher, null);
        var headers = new DefaultHttpHeaders();
        headers.add("X-Forwarded-For", "1.1.1.1, 203.0.113.10");

        var resolution = handler.resolveClientIp(headers, InetAddresses.forString("127.0.0.1"));

        assertThat(resolution.clientIp().getHostAddress()).isEqualTo("203.0.113.10");
        assertThat(resolution.trustedHopsInHeader()).isEqualTo(0);
    }

    @Test
    void skipsMultipleTrustedProxiesInXForwardedForChain() {
        var matcher = new TrustedProxyMatcher(List.of("127.0.0.1", "198.51.100.0/24"));
        var handler = new TrustedProxyForwardedHeaderHandler(matcher, null);
        var headers = new DefaultHttpHeaders();
        headers.add("X-Forwarded-For", "1.1.1.1, 203.0.113.10, 198.51.100.25");

        var resolution = handler.resolveClientIp(headers, InetAddresses.forString("127.0.0.1"));

        assertThat(resolution.clientIp().getHostAddress()).isEqualTo("203.0.113.10");
        assertThat(resolution.trustedHopsInHeader()).isEqualTo(1);
    }

    @Test
    void mergesMultipleXForwardedForHeaderLines() {
        var matcher = new TrustedProxyMatcher(ProxyProperties.DEFAULT_TRUSTED_PROXIES);
        var handler = new TrustedProxyForwardedHeaderHandler(matcher, null);
        var headers = new DefaultHttpHeaders();
        headers.add("X-Forwarded-For", "1.1.1.1");
        headers.add("X-Forwarded-For", "203.0.113.42");

        var resolution = handler.resolveClientIp(headers, InetAddresses.forString("172.17.0.1"));

        assertThat(resolution.clientIp().getHostAddress()).isEqualTo("203.0.113.42");
    }

    @Test
    void stopsTraversalOnInvalidTokenInXForwardedFor() {
        var matcher = new TrustedProxyMatcher(ProxyProperties.DEFAULT_TRUSTED_PROXIES);
        var handler = new TrustedProxyForwardedHeaderHandler(matcher, null);

        var headersWithClient = new DefaultHttpHeaders();
        headersWithClient.add("X-Forwarded-For", "<script>, unknown, 203.0.113.10");
        assertThat(handler.resolveClientIp(headersWithClient, InetAddresses.forString("127.0.0.1"))
                        .clientIp()
                        .getHostAddress())
                .isEqualTo("203.0.113.10");

        var headersWithInvalidAfterTrusted = new DefaultHttpHeaders();
        headersWithInvalidAfterTrusted.add("X-Forwarded-For", "203.0.113.99, evil, 10.0.0.5");
        assertThat(handler.resolveClientIp(headersWithInvalidAfterTrusted, InetAddresses.forString("127.0.0.1"))
                        .clientIp()
                        .getHostAddress())
                .isEqualTo("127.0.0.1");

        var headersAllInvalid = new DefaultHttpHeaders();
        headersAllInvalid.add("X-Forwarded-For", "not-an-ip");
        assertThat(handler.resolveClientIp(headersAllInvalid, InetAddresses.forString("127.0.0.1"))
                        .clientIp()
                        .getHostAddress())
                .isEqualTo("127.0.0.1");
    }

    @Test
    void returnsLeftmostValidIpWhenEntireChainIsTrusted() {
        var matcher = new TrustedProxyMatcher(ProxyProperties.DEFAULT_TRUSTED_PROXIES);
        var handler = new TrustedProxyForwardedHeaderHandler(matcher, null);
        var headers = new DefaultHttpHeaders();
        headers.add("X-Forwarded-For", "10.0.0.2, 172.17.0.2");

        var resolution = handler.resolveClientIp(headers, InetAddresses.forString("127.0.0.1"));

        assertThat(resolution.clientIp().getHostAddress()).isEqualTo("10.0.0.2");
        assertThat(resolution.trustedHopsInHeader()).isEqualTo(1);
    }

    @Test
    void fallsBackToXRealIpOnlyWhenXForwardedForIsAbsent() {
        var matcher = new TrustedProxyMatcher(ProxyProperties.DEFAULT_TRUSTED_PROXIES);
        var handler = new TrustedProxyForwardedHeaderHandler(matcher, null);

        var realIpOnly = new DefaultHttpHeaders();
        realIpOnly.add("X-Real-IP", "203.0.113.55");
        assertThat(handler.resolveClientIp(realIpOnly, InetAddresses.forString("127.0.0.1"))
                        .clientIp()
                        .getHostAddress())
                .isEqualTo("203.0.113.55");

        var bothHeaders = new DefaultHttpHeaders();
        bothHeaders.add("X-Forwarded-For", "203.0.113.10");
        bothHeaders.add("X-Real-IP", "203.0.113.55");
        assertThat(handler.resolveClientIp(bothHeaders, InetAddresses.forString("127.0.0.1"))
                        .clientIp()
                        .getHostAddress())
                .isEqualTo("203.0.113.10");
    }

    @Test
    void honorsExplicitClientIpHeaderWithoutFallingBackToXForwardedFor() {
        var matcher = new TrustedProxyMatcher(ProxyProperties.DEFAULT_TRUSTED_PROXIES);
        var handler = new TrustedProxyForwardedHeaderHandler(matcher, "CF-Connecting-IP");

        var validHeaders = new DefaultHttpHeaders();
        validHeaders.add("CF-Connecting-IP", "203.0.113.77");
        validHeaders.add("X-Forwarded-For", "1.1.1.1");
        assertThat(handler.resolveClientIp(validHeaders, InetAddresses.forString("127.0.0.1"))
                        .clientIp()
                        .getHostAddress())
                .isEqualTo("203.0.113.77");

        var missingHeader = new DefaultHttpHeaders();
        missingHeader.add("X-Forwarded-For", "1.1.1.1");
        assertThat(handler.resolveClientIp(missingHeader, InetAddresses.forString("127.0.0.1"))
                        .clientIp()
                        .getHostAddress())
                .isEqualTo("127.0.0.1");
    }

    @Test
    void nettyServerHonorsHeadersFromTrustedPeerAndIgnoresSpoofedLeftEntries() {
        var matcher = new TrustedProxyMatcher(ProxyProperties.DEFAULT_TRUSTED_PROXIES);
        var handler = new TrustedProxyForwardedHeaderHandler(matcher, null);
        var server = HttpServer.create()
                .host("127.0.0.1")
                .port(0)
                .forwarded(handler)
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
                        h.add("X-Forwarded-For", "1.1.1.1, 203.0.113.88");
                        h.add("X-Forwarded-Proto", "http, https");
                        h.add("X-Forwarded-Host", "evil.example, halo.run");
                        h.add("X-Forwarded-Port", "80, 6666");
                    })
                    .get()
                    .uri("http://127.0.0.1:" + server.port() + "/test")
                    .responseContent()
                    .aggregate()
                    .asString()
                    .block();
            assertThat(body).isEqualTo("https|halo.run:6666|203.0.113.88");
        } finally {
            server.disposeNow();
        }
    }

    @Test
    void nettyServerIgnoresAllForwardedHeadersWhenPeerIsUntrusted() {
        // Trust only a non-loopback subnet so 127.0.0.1 behaves as an untrusted peer.
        var matcher = new TrustedProxyMatcher(List.of("198.51.100.0/24"));
        var handler = new TrustedProxyForwardedHeaderHandler(matcher, "CF-Connecting-IP");
        var server = HttpServer.create()
                .host("127.0.0.1")
                .port(0)
                .forwarded(handler)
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
                        h.add("CF-Connecting-IP", "203.0.113.99");
                        h.add("X-Forwarded-For", "203.0.113.88");
                        h.add("X-Real-IP", "203.0.113.77");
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
    void nettyServerIgnoresInvalidForwardedHostAndPort() {
        var matcher = new TrustedProxyMatcher(ProxyProperties.DEFAULT_TRUSTED_PROXIES);
        var handler = new TrustedProxyForwardedHeaderHandler(matcher, null);
        var server = HttpServer.create()
                .host("127.0.0.1")
                .port(0)
                .forwarded(handler)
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
            String invalidHostAndPort = HttpClient.create()
                    .headers(h -> {
                        h.add("X-Forwarded-For", "203.0.113.10");
                        h.add("X-Forwarded-Proto", "https");
                        h.add("X-Forwarded-Host", "example.com:abc");
                        h.add("X-Forwarded-Port", "99999");
                    })
                    .get()
                    .uri("http://127.0.0.1:" + server.port() + "/test")
                    .responseContent()
                    .aggregate()
                    .asString()
                    .block();
            assertThat(invalidHostAndPort).isEqualTo("https|127.0.0.1:" + server.port() + "|203.0.113.10");

            String invalidPort = HttpClient.create()
                    .headers(h -> {
                        h.add("X-Forwarded-For", "203.0.113.11");
                        h.add("X-Forwarded-Host", "halo.run");
                        h.add("X-Forwarded-Port", "abc");
                    })
                    .get()
                    .uri("http://127.0.0.1:" + server.port() + "/test")
                    .responseContent()
                    .aggregate()
                    .asString()
                    .block();
            assertThat(invalidPort).isEqualTo("http|halo.run:80|203.0.113.11");
        } finally {
            server.disposeNow();
        }
    }
}
