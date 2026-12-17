package run.halo.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;
import static org.springframework.web.reactive.function.server.RequestPredicates.GET;
import static org.springframework.web.reactive.function.server.RouterFunctions.route;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpStatus;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.test.StepVerifier;
import run.halo.app.infra.utils.IpAddressUtils;

@SpringBootTest(
        webEnvironment = RANDOM_PORT,
        properties = {
            "server.request.header.forwarded.strategy=web-server",
            "halo.proxy.trusted-proxies=",
        })
class UntrustedProxyForwardHeaderIntegrationTest {

    @LocalServerPort
    int port;

    @Test
    void shouldIgnoreAllForwardedHeadersWhenTrustedProxiesEmpty() {
        var uriResponse = WebClient.create("http://127.0.0.1:" + port)
                .get()
                .uri("/untrusted-print-uri")
                .header("X-Forwarded-Proto", "https")
                .header("X-Forwarded-Host", "evil.example")
                .header("X-Forwarded-Port", "6666")
                .header("X-Forwarded-For", "203.0.113.10")
                .retrieve()
                .toEntity(String.class);
        StepVerifier.create(uriResponse)
                .assertNext(entity -> {
                    assertEquals(HttpStatus.OK, entity.getStatusCode());
                    assertEquals("\"http://127.0.0.1:" + port + "/untrusted-print-uri\"", entity.getBody());
                })
                .verifyComplete();

        var ipResponse = WebClient.create("http://127.0.0.1:" + port)
                .get()
                .uri("/untrusted-print-client-ip")
                .header("X-Forwarded-For", "203.0.113.10")
                .header("X-Real-IP", "203.0.113.11")
                .header("CF-Connecting-IP", "203.0.113.12")
                .retrieve()
                .toEntity(String.class);
        StepVerifier.create(ipResponse)
                .assertNext(entity -> {
                    assertEquals(HttpStatus.OK, entity.getStatusCode());
                    assertEquals("127.0.0.1", entity.getBody());
                })
                .verifyComplete();
    }

    @TestConfiguration
    static class Configuration {

        @Bean
        RouterFunction<ServerResponse> untrustedPrintEndpoints() {
            return route(GET("/untrusted-print-uri"), request -> {
                        var uri = request.exchange().getRequest().getURI();
                        return ServerResponse.ok().bodyValue(uri);
                    })
                    .andRoute(GET("/untrusted-print-client-ip"), request -> {
                        var ip = IpAddressUtils.getIpAddress(request);
                        return ServerResponse.ok().bodyValue(ip);
                    });
        }
    }
}
