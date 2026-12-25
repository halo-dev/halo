package run.halo.app.security.device;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockUser;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.springSecurity;

import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Sort;
import org.springframework.http.codec.json.JacksonJsonEncoder;
import org.springframework.mock.web.server.MockWebSession;
import org.springframework.session.ReactiveFindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.server.HandlerStrategies;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import run.halo.app.core.extension.Device;
import run.halo.app.extension.ListOptions;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.ReactiveExtensionClient;
import run.halo.app.infra.utils.JacksonUtils;

/** Tests for {@link DeviceEndpoint}. */
@ExtendWith(MockitoExtension.class)
class DeviceEndpointTest {

    @Mock
    ReactiveExtensionClient client;

    @Mock
    ReactiveFindByIndexNameSessionRepository<Session> sessionRepository;

    @Mock
    DeviceService deviceService;

    @InjectMocks
    DeviceEndpoint endpoint;

    WebTestClient webClient;

    MockWebSession webSession = new MockWebSession();

    @BeforeEach
    void setUp() {
        webClient = WebTestClient.bindToRouterFunction(endpoint.endpoint())
                .handlerStrategies(HandlerStrategies.builder()
                        .codecs(configurer -> configurer
                                .defaultCodecs()
                                .jacksonJsonEncoder(new JacksonJsonEncoder(JacksonUtils.MAPPER)))
                        .build())
                .webSessionManager(exchange -> Mono.just(webSession))
                .apply(springSecurity())
                .build();
    }

    @Test
    void shouldHideSessionIdAndKeepDeviceStateWithoutMutatingPersistedDevices() {
        var originalLastAccessedTime = Instant.parse("2026-01-01T00:00:00Z");
        var sessionLastAccessedTime = Instant.parse("2026-01-02T00:00:00Z");
        var currentDevice = device("current-device", webSession.getId(), "10.0.0.1", originalLastAccessedTime);
        var inactiveDevice = device("inactive-device", "inactive-session", "10.0.0.2", originalLastAccessedTime);

        var currentSession = mock(Session.class);
        when(currentSession.getLastAccessedTime()).thenReturn(sessionLastAccessedTime);
        when(currentSession.isExpired()).thenReturn(false);
        when(sessionRepository.findByPrincipalName("alice"))
                .thenReturn(Mono.just(Map.of(webSession.getId(), currentSession)));
        when(client.listAll(eq(Device.class), any(ListOptions.class), any(Sort.class)))
                .thenReturn(Flux.just(inactiveDevice, currentDevice));

        webClient
                .mutate()
                .apply(mockUser("alice"))
                .build()
                .get()
                .uri("/devices")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.length()")
                .isEqualTo(2)
                .jsonPath("$[0].device.metadata.name")
                .isEqualTo("current-device")
                .jsonPath("$[0].currentDevice")
                .isEqualTo(true)
                .jsonPath("$[0].active")
                .isEqualTo(true)
                .jsonPath("$[0].device.spec.principalName")
                .isEqualTo("alice")
                .jsonPath("$[0].device.spec.ipAddress")
                .isEqualTo("10.0.0.1")
                .jsonPath("$[0].device.spec.userAgent")
                .isEqualTo("Test Agent")
                .jsonPath("$[0].device.spec.lastAccessedTime")
                .isEqualTo(sessionLastAccessedTime.toString())
                .jsonPath("$[0].device.spec.lastAuthenticatedTime")
                .isEqualTo("2025-12-02T00:00:00Z")
                .jsonPath("$[0].device.status.browser")
                .isEqualTo("Chrome")
                .jsonPath("$[0].device.status.os")
                .isEqualTo("Linux")
                .jsonPath("$[0].device.spec.sessionId")
                .doesNotExist()
                .jsonPath("$[1].device.metadata.name")
                .isEqualTo("inactive-device")
                .jsonPath("$[1].currentDevice")
                .isEqualTo(false)
                .jsonPath("$[1].active")
                .isEqualTo(false)
                .jsonPath("$[1].device.spec.lastAccessedTime")
                .isEqualTo(originalLastAccessedTime.toString())
                .jsonPath("$[1].device.spec.sessionId")
                .doesNotExist()
                .consumeWith(result ->
                        assertThat(new String(result.getResponseBody(), UTF_8)).doesNotContain("\"sessionId\""));

        assertThat(currentDevice.getSpec().getSessionId()).isEqualTo(webSession.getId());
        assertThat(currentDevice.getSpec().getLastAccessedTime()).isEqualTo(originalLastAccessedTime);
        assertThat(inactiveDevice.getSpec().getSessionId()).isEqualTo("inactive-session");
        assertThat(inactiveDevice.getSpec().getLastAccessedTime()).isEqualTo(originalLastAccessedTime);
        verify(client, never()).update(any(Device.class));
    }

    private static Device device(String name, String sessionId, String ipAddress, Instant lastAccessedTime) {
        var metadata = new Metadata();
        metadata.setName(name);
        metadata.setCreationTimestamp(Instant.parse("2025-12-01T00:00:00Z"));
        var device = new Device();
        device.setMetadata(metadata);
        device.setSpec(new Device.Spec()
                .setSessionId(sessionId)
                .setPrincipalName("alice")
                .setIpAddress(ipAddress)
                .setUserAgent("Test Agent")
                .setLastAccessedTime(lastAccessedTime)
                .setLastAuthenticatedTime(Instant.parse("2025-12-02T00:00:00Z")));
        device.getStatus().setBrowser("Chrome").setOs("Linux");
        return device;
    }
}
