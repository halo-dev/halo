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
            "server.request.header.forwarded.naming=rfc-7239",
        })
class UnsupportedForwardedHeadersIntegrationTest {

    @LocalServerPort
    int port;

    @Test
    void shouldIgnoreForwardedHeadersWhenNamingIsUnsupported() {
        var response = WebClient.create("http://127.0.0.1:" + port)
                .get()
                .uri("/unsupported-forwarded-uri-and-ip")
                .header("Forwarded", "proto=https;host=evil.example;port=6666")
                .header("X-Forwarded-For", "203.0.113.10")
                .header("X-Forwarded-Proto", "https")
                .header("X-Forwarded-Host", "evil.example")
                .header("X-Forwarded-Port", "6666")
                .retrieve()
                .toEntity(String.class);
        StepVerifier.create(response)
                .assertNext(entity -> {
                    assertEquals(HttpStatus.OK, entity.getStatusCode());
                    assertEquals(
                            "http://127.0.0.1:" + port + "/unsupported-forwarded-uri-and-ip|127.0.0.1",
                            entity.getBody());
                })
                .verifyComplete();
    }

    @TestConfiguration
    static class Configuration {

        @Bean
        RouterFunction<ServerResponse> unsupportedForwardedEndpoints() {
            return route(GET("/unsupported-forwarded-uri-and-ip"), request -> {
                var uri = request.exchange().getRequest().getURI();
                var ip = IpAddressUtils.getIpAddress(request);
                return ServerResponse.ok().bodyValue(uri + "|" + ip);
            });
        }
    }
}
