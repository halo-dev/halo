package run.halo.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.boot.test.context.SpringBootTest.WebEnvironment.RANDOM_PORT;
import static org.springframework.web.reactive.function.server.RequestPredicates.GET;
import static org.springframework.web.reactive.function.server.RouterFunctions.route;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpStatus;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerResponse;
import org.springframework.web.server.adapter.ForwardedHeaderTransformer;
import reactor.test.StepVerifier;
import run.halo.app.infra.utils.IpAddressUtils;

@SpringBootTest(
        webEnvironment = RANDOM_PORT,
        properties = {
            "server.request.header.forwarded.strategy=framework",
            "halo.proxy.trusted-proxies=198.51.100.0/24",
        })
class FrameworkForwardedHeadersIntegrationTest {

    @LocalServerPort
    int port;

    @Autowired
    ForwardedHeaderTransformer forwardedHeaderTransformer;

    @Test
    void shouldNotBypassTrustedProxyValidationWithFrameworkStrategy() {
        assertTrue(forwardedHeaderTransformer.isRemoveOnly());

        var response = WebClient.create("http://127.0.0.1:" + port)
                .get()
                .uri("/framework-forwarded-uri-and-ip")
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
                            "http://127.0.0.1:" + port + "/framework-forwarded-uri-and-ip|127.0.0.1", entity.getBody());
                })
                .verifyComplete();
    }

    @TestConfiguration
    static class Configuration {

        @Bean
        RouterFunction<ServerResponse> frameworkForwardedEndpoints() {
            return route(GET("/framework-forwarded-uri-and-ip"), request -> {
                var uri = request.exchange().getRequest().getURI();
                var ip = IpAddressUtils.getIpAddress(request);
                return ServerResponse.ok().bodyValue(uri + "|" + ip);
            });
        }
    }
}
