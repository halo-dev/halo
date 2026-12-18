package run.halo.app.theme.endpoint;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.server.ResponseStatusException;
import reactor.core.publisher.Mono;
import run.halo.app.core.extension.ThemeVisual;
import run.halo.app.infra.utils.JacksonUtils;
import run.halo.app.theme.visual.SaveThemeVisualDocumentRequest;
import run.halo.app.theme.visual.ThemeVisualDetail;
import run.halo.app.theme.visual.ThemeVisualDocumentView;
import run.halo.app.theme.visual.ThemeVisualService;

@ExtendWith(MockitoExtension.class)
class ThemeVisualEndpointTest {

    @Mock
    ThemeVisualService themeVisualService;

    @InjectMocks
    ThemeVisualEndpoint endpoint;

    WebTestClient webClient;

    @BeforeEach
    void setUp() {
        webClient = WebTestClient.bindToRouterFunction(endpoint.endpoint()).build();
    }

    @Test
    void shouldFetchManifest() {
        var template = new ThemeVisual.Template();
        template.setName("index");
        var detail = new ThemeVisualDetail(new ThemeVisual(), List.of(template));
        when(themeVisualService.getDetail("test-theme")).thenReturn(Mono.just(detail));

        webClient
                .get()
                .uri("/themes/test-theme/visual")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.templates[0].name")
                .isEqualTo("index");
    }

    @Test
    void shouldFetchDocument() {
        var view = new ThemeVisualDocumentView(new ThemeVisual.Template(), document(), "7");
        when(themeVisualService.getDocument("test-theme", "index")).thenReturn(Mono.just(view));

        webClient
                .get()
                .uri("/themes/test-theme/visual/documents/index")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.revision")
                .isEqualTo("7")
                .jsonPath("$.document.template")
                .isEqualTo("index");
    }

    @Test
    void shouldSaveDocument() {
        var view = new ThemeVisualDocumentView(new ThemeVisual.Template(), document(), "8");
        when(themeVisualService.saveDocument(eq("test-theme"), eq("index"), any()))
                .thenReturn(Mono.just(view));

        webClient
                .put()
                .uri("/themes/test-theme/visual/documents/index")
                .bodyValue(new SaveThemeVisualDocumentRequest(document(), "7"))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.revision")
                .isEqualTo("8");

        verify(themeVisualService).saveDocument(eq("test-theme"), eq("index"), any());
    }

    @Test
    void shouldReturnConflict() {
        when(themeVisualService.saveDocument(eq("test-theme"), eq("index"), any()))
                .thenReturn(Mono.error(new ResponseStatusException(HttpStatus.CONFLICT, "problemDetail.conflict")));

        webClient
                .put()
                .uri("/themes/test-theme/visual/documents/index")
                .bodyValue(new SaveThemeVisualDocumentRequest(document(), "6"))
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.CONFLICT);
    }

    private static tools.jackson.databind.node.ObjectNode document() {
        return (tools.jackson.databind.node.ObjectNode) JacksonUtils.MAPPER.readTree("""
                {
                  "schemaVersion": 1,
                  "template": "index",
                  "sections": []
                }
                """);
    }
}
