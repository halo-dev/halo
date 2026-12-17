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
            "server.forward-headers-strategy=",
            "server.request.header.forwarded.strategy=web-server",
        })
class ForwardedRequestHeadersStrategyIntegrationTest {

    @LocalServerPort
    int port;

    @Test
    void shouldResolveClientIpRightToLeftFromTrustedProxy() {
        var response = WebClient.create("http://127.0.0.1:" + port)
                .get()
                .uri("/forwarded-print-client-ip")
                .header("X-Forwarded-For", "1.1.1.1, 203.0.113.251")
                .retrieve()
                .toEntity(String.class);
        StepVerifier.create(response)
                .assertNext(entity -> {
                    assertEquals(HttpStatus.OK, entity.getStatusCode());
                    assertEquals("203.0.113.251", entity.getBody());
                })
                .verifyComplete();
    }

    @Test
    void shouldApplyXForwardHeadersFromTrustedProxy() {
        var response = WebClient.create("http://127.0.0.1:" + port)
                .get()
                .uri("/forwarded-print-uri")
                .header("X-Forwarded-Proto", "https")
                .header("X-Forwarded-Host", "proxy.example")
                .header("X-Forwarded-Port", "6666")
                .retrieve()
                .toEntity(String.class);
        StepVerifier.create(response)
                .assertNext(entity -> {
                    assertEquals(HttpStatus.OK, entity.getStatusCode());
                    assertEquals("\"https://proxy.example:6666/forwarded-print-uri\"", entity.getBody());
                })
                .verifyComplete();
    }

    @TestConfiguration
    static class Configuration {

        @Bean
        RouterFunction<ServerResponse> forwardedPrintEndpoints() {
            return route(GET("/forwarded-print-uri"), request -> {
                        var uri = request.exchange().getRequest().getURI();
                        return ServerResponse.ok().bodyValue(uri);
                    })
                    .andRoute(GET("/forwarded-print-client-ip"), request -> {
                        var ip = IpAddressUtils.getIpAddress(request);
                        return ServerResponse.ok().bodyValue(ip);
                    });
        }
    }
}
