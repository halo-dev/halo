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
            "server.request.header.forwarded.strategy=",
            "server.forward-headers-strategy=native",
        })
class XForwardHeaderTest {

    @LocalServerPort
    int port;

    @Test
    void shouldGetCorrectProtoFromXForwardHeaders() {
        var response = WebClient.create("http://localhost:" + port)
                .get()
                .uri("/print-uri")
                .header("X-Forwarded-Proto", "https")
                .header("X-Forwarded-Host", "halo.run")
                .header("X-Forwarded-Port", "6666")
                .retrieve()
                .toEntity(String.class);
        StepVerifier.create(response)
                .assertNext(entity -> {
                    assertEquals(HttpStatus.OK, entity.getStatusCode());
                    assertEquals("\"https://halo.run:6666/print-uri\"", entity.getBody());
                })
                .verifyComplete();
    }

    @Test
    void shouldResolveClientIpRightToLeftFromTrustedProxy() {
        var response = WebClient.create("http://127.0.0.1:" + port)
                .get()
                .uri("/print-client-ip")
                .header("X-Forwarded-For", "1.1.1.1, 203.0.113.10, 10.0.0.2")
                .retrieve()
                .toEntity(String.class);
        StepVerifier.create(response)
                .assertNext(entity -> {
                    assertEquals(HttpStatus.OK, entity.getStatusCode());
                    assertEquals("203.0.113.10", entity.getBody());
                })
                .verifyComplete();
    }

    @Test
    void shouldFallbackToXRealIpFromTrustedProxyWhenXForwardedForAbsent() {
        var response = WebClient.create("http://127.0.0.1:" + port)
                .get()
                .uri("/print-client-ip")
                .header("X-Real-IP", "203.0.113.25")
                .retrieve()
                .toEntity(String.class);
        StepVerifier.create(response)
                .assertNext(entity -> {
                    assertEquals(HttpStatus.OK, entity.getStatusCode());
                    assertEquals("203.0.113.25", entity.getBody());
                })
                .verifyComplete();
    }

    @TestConfiguration
    static class Configuration {

        @Bean
        RouterFunction<ServerResponse> printUri() {
            return route(GET("/print-uri"), request -> {
                        var uri = request.exchange().getRequest().getURI();
                        return ServerResponse.ok().bodyValue(uri);
                    })
                    .andRoute(GET("/print-client-ip"), request -> {
                        var ip = IpAddressUtils.getIpAddress(request);
                        return ServerResponse.ok().bodyValue(ip);
                    });
        }
    }
}
