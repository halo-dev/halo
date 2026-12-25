package run.halo.app.core.endpoint.console;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockUser;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.springSecurity;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;
import run.halo.app.core.extension.User;
import run.halo.app.core.user.service.UserService;
import run.halo.app.extension.Metadata;

@ExtendWith(MockitoExtension.class)
class ConsoleUserEndpointTest {

    @Mock
    UserService userService;

    WebTestClient webClient;

    @BeforeEach
    void setUp() {
        webClient = WebTestClient.bindToRouterFunction(new ConsoleUserEndpoint(userService).endpoint())
                .apply(springSecurity())
                .build()
                .mutateWith(mockUser("operator"));
    }

    @Test
    void shouldRedactSecretsWhenEnablingUser() {
        var user = createUserWithSecrets("alice");
        when(userService.enable("alice")).thenReturn(Mono.just(user));

        webClient
                .post()
                .uri("/users/alice/enable")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.metadata.name")
                .isEqualTo("alice")
                .jsonPath("$.spec.displayName")
                .isEqualTo("Alice")
                .jsonPath("$.spec.email")
                .isEqualTo("alice@example.com")
                .jsonPath("$.spec.password")
                .doesNotExist()
                .jsonPath("$.spec.totpEncryptedSecret")
                .doesNotExist();

        assertThat(user.getSpec().getPassword()).isEqualTo("hashed-password");
        assertThat(user.getSpec().getTotpEncryptedSecret()).isEqualTo("encrypted-totp-secret");
    }

    @Test
    void shouldRedactSecretsWhenDisablingUser() {
        var user = createUserWithSecrets("alice");
        when(userService.disable("alice")).thenReturn(Mono.just(user));

        webClient
                .post()
                .uri("/users/alice/disable")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.metadata.name")
                .isEqualTo("alice")
                .jsonPath("$.spec.displayName")
                .isEqualTo("Alice")
                .jsonPath("$.spec.email")
                .isEqualTo("alice@example.com")
                .jsonPath("$.spec.password")
                .doesNotExist()
                .jsonPath("$.spec.totpEncryptedSecret")
                .doesNotExist();

        assertThat(user.getSpec().getPassword()).isEqualTo("hashed-password");
        assertThat(user.getSpec().getTotpEncryptedSecret()).isEqualTo("encrypted-totp-secret");
    }

    private static User createUserWithSecrets(String username) {
        var metadata = new Metadata();
        metadata.setName(username);
        var spec = new User.UserSpec();
        spec.setDisplayName("Alice");
        spec.setEmail("alice@example.com");
        spec.setPassword("hashed-password");
        spec.setTotpEncryptedSecret("encrypted-totp-secret");
        var user = new User();
        user.setMetadata(metadata);
        user.setSpec(spec);
        return user;
    }
}
