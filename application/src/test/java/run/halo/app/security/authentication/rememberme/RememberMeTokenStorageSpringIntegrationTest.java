package run.halo.app.security.authentication.rememberme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.csrf;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.http.MediaType;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;
import run.halo.app.core.extension.RememberMeToken;
import run.halo.app.core.extension.Role;
import run.halo.app.core.user.service.RoleService;
import run.halo.app.extension.ConfigMap;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.index.IndexEngine;

/**
 * Full Spring Boot integration test verifying that {@link RememberMeToken} runs end-to-end on its dedicated SQL table
 * ({@code remember_me_tokens}) initialized via {@code schema-*.sql}, has zero in-memory indices, works with
 * {@link PersistentRememberMeTokenRepository} and generic Extension REST APIs (including {@code labelSelector},
 * {@code fieldSelector}, and JSON Patch), and never writes to the legacy {@code extensions} table.
 */
@DirtiesContext
@SpringBootTest
@AutoConfigureWebTestClient
class RememberMeTokenStorageSpringIntegrationTest {

    @Autowired
    WebTestClient webClient;

    @Autowired
    PersistentRememberMeTokenRepository tokenRepository;

    @Autowired
    RememberMeTokenStorage tokenStorage;

    @Autowired
    IndexEngine indexEngine;

    @Autowired
    DatabaseClient databaseClient;

    @MockitoBean
    RoleService roleService;

    @BeforeEach
    void setUp() {
        var rule = new Role.PolicyRule.Builder()
                .apiGroups("*")
                .resources("*")
                .verbs("*")
                .build();
        var role = new Role();
        role.setMetadata(new Metadata());
        role.getMetadata().setName("super-role");
        role.setRules(List.of(rule));
        when(roleService.listDependenciesFlux(anySet())).thenReturn(Flux.just(role));
        webClient = webClient.mutateWith(csrf());
    }

    @AfterEach
    void cleanUp() {
        tokenStorage.truncateAll().block();
    }

    @Test
    void rememberMeTokenShouldBypassInMemoryIndexWhileLegacySchemesKeepIndex() {
        assertThatThrownBy(() -> indexEngine.getIndicesManager().get(RememberMeToken.class))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("No indices found");

        // Unmigrated schemes still use in-memory indices as before.
        assertThat(indexEngine.getIndicesManager().get(ConfigMap.class)).isNotNull();
    }

    @Test
    void persistentRememberMeTokenRepositoryShouldWorkPurelyViaSql() {
        var token = new RememberMeToken();
        var meta = new Metadata();
        meta.setGenerateName("token-");
        meta.setLabels(Map.of("device", "laptop"));
        token.setMetadata(meta);
        token.setSpec(new RememberMeToken.Spec()
                .setUsername("alice")
                .setSeries("series-sql-1")
                .setTokenValue("value-1")
                .setLastUsed(Instant.parse("2026-04-01T00:00:00Z")));

        var created = tokenRepository.createNewToken(token).block();
        assertThat(created).isNotNull();
        var name = created.getMetadata().getName();

        var found = tokenRepository.getTokenForSeries("series-sql-1").block();
        assertThat(found).isNotNull();
        assertThat(found.getMetadata().getName()).isEqualTo(name);
        assertThat(found.getMetadata().getLabels()).containsEntry("device", "laptop");

        found.getSpec().setPreviousTokenValue("value-1");
        found.getSpec().setTokenValue("value-2");
        var updated = tokenRepository.updateToken(found).block();
        assertThat(updated.getMetadata().getVersion()).isEqualTo(1L);

        // Verify zero rows in legacy extensions table for remembermetokens
        Long legacyCount = databaseClient
                .sql("SELECT COUNT(*) FROM extensions WHERE name LIKE '/registry/security.halo.run/remembermetokens/%'")
                .map(row -> row.get(0, Long.class))
                .one()
                .block();
        assertThat(legacyCount).isZero();

        // Remove by series (soft delete)
        tokenRepository.removeToken("series-sql-1").block();
        assertThat(tokenRepository.getTokenForSeries("series-sql-1").block()).isNull();
    }

    @Test
    @WithMockUser
    void genericExtensionRestEndpointsShouldWorkWithLabelsAndJsonPatch() {
        var token = new RememberMeToken();
        var meta = new Metadata();
        meta.setName("rest-token-1");
        meta.setLabels(Map.of("client", "web", "env", "prod"));
        token.setMetadata(meta);
        token.setSpec(new RememberMeToken.Spec()
                .setUsername("bob")
                .setSeries("series-rest-1")
                .setTokenValue("tv-rest-1")
                .setLastUsed(Instant.parse("2026-04-02T00:00:00Z")));

        // POST create
        webClient
                .post()
                .uri("/apis/security.halo.run/v1alpha1/remembermetokens")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(token)
                .exchange()
                .expectStatus()
                .isCreated()
                .expectBody(RememberMeToken.class)
                .consumeWith(res -> {
                    var body = res.getResponseBody();
                    assertThat(body).isNotNull();
                    assertThat(body.getMetadata().getName()).isEqualTo("rest-token-1");
                    assertThat(body.getMetadata().getVersion()).isEqualTo(0L);
                });

        // GET list filtered by labelSelector + fieldSelector
        webClient
                .get()
                .uri(uriBuilder -> uriBuilder
                        .path("/apis/security.halo.run/v1alpha1/remembermetokens")
                        .queryParam("labelSelector", "client=web")
                        .queryParam("fieldSelector", "spec.series=series-rest-1")
                        .build())
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.total")
                .isEqualTo(1)
                .jsonPath("$.items[0].metadata.name")
                .isEqualTo("rest-token-1");

        // PATCH with application/json-patch+json
        webClient
                .patch()
                .uri("/apis/security.halo.run/v1alpha1/remembermetokens/rest-token-1")
                .contentType(MediaType.valueOf("application/json-patch+json"))
                .bodyValue("""
                        [
                          {"op": "replace", "path": "/spec/tokenValue", "value": "tv-patched"},
                          {"op": "replace", "path": "/metadata/labels/client", "value": "mobile"}
                        ]
                        """)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(RememberMeToken.class)
                .consumeWith(res -> {
                    var patched = res.getResponseBody();
                    assertThat(patched).isNotNull();
                    assertThat(patched.getSpec().getTokenValue()).isEqualTo("tv-patched");
                    assertThat(patched.getMetadata().getLabels()).containsEntry("client", "mobile");
                    assertThat(patched.getMetadata().getVersion()).isEqualTo(1L);
                });

        // Verify updated label is immediately queryable via SQL
        webClient
                .get()
                .uri(uriBuilder -> uriBuilder
                        .path("/apis/security.halo.run/v1alpha1/remembermetokens")
                        .queryParam("labelSelector", "client=mobile")
                        .build())
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.total")
                .isEqualTo(1);

        // DELETE
        webClient
                .delete()
                .uri("/apis/security.halo.run/v1alpha1/remembermetokens/rest-token-1")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(RememberMeToken.class)
                .consumeWith(
                        res -> assertThat(res.getResponseBody().getMetadata().getDeletionTimestamp())
                                .isNotNull());
    }
}
