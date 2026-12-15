package run.halo.app.theme.router.factories;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.util.List;
import java.util.Locale;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.reactive.function.server.MockServerRequest;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.server.RenderingResponse;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import run.halo.app.core.extension.User;
import run.halo.app.core.user.service.UserService;
import run.halo.app.extension.GroupVersionKind;
import run.halo.app.extension.ListResult;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.Ref;
import run.halo.app.localization.LocalizationContext;
import run.halo.app.localization.LocalizationScope;
import run.halo.app.localization.ResourcePresentationService;
import run.halo.app.theme.finders.PostFinder;
import run.halo.app.theme.finders.vo.UserVo;
import run.halo.app.theme.router.ModelConst;

/**
 * Tests for {@link AuthorPostsRouteFactory}.
 *
 * @author guqing
 * @since 2.0.0
 */
@ExtendWith(MockitoExtension.class)
class AuthorPostsRouteFactoryTest extends RouteFactoryTestSuite {
    @Mock
    PostFinder postFinder;

    @Mock
    UserService userService;

    @Mock
    ResourcePresentationService presentation;

    @InjectMocks
    AuthorPostsRouteFactory authorPostsRouteFactory;

    @BeforeEach
    void setupPresentation() {
        lenient()
                .when(presentation.present(any(User.class)))
                .thenAnswer(invocation -> Mono.just(invocation.getArgument(0)));
    }

    @Test
    void create() {
        when(postFinder.listByOwner(eq(1), anyInt(), eq("fake-user")))
                .thenReturn(Mono.just(new ListResult<>(1, 10, 1, List.of())));
        when(userService.getUserOrGhost("fake-user")).thenReturn(Mono.just(createUser("fake-user")));

        RouterFunction<ServerResponse> routerFunction = authorPostsRouteFactory.create(null);
        WebTestClient webClient = getWebTestClient(routerFunction);

        webClient.get().uri("/authors/fake-user").exchange().expectStatus().isOk();

        webClient
                .get()
                .uri("/authors/fake-user/page/p")
                .exchange()
                .expectStatus()
                .isNotFound();

        webClient
                .get()
                .uri("/authors/fake-user/page/abc")
                .exchange()
                .expectStatus()
                .isNotFound();
    }

    @Test
    void projectsAuthorTemplateVariableAndKeepsPasswordProtected() {
        var source = createUser("author");
        source.getSpec().setDisplayName("原作者");
        source.getSpec().setPassword("password-hash");
        var translated = createUser("author");
        translated.getSpec().setDisplayName("Author");
        translated.getSpec().setPassword("password-hash");
        var context = new LocalizationContext(Locale.CHINA, Locale.ENGLISH, List.of(), LocalizationScope.PUBLIC_PAGE);
        when(postFinder.listByOwner(eq(1), anyInt(), eq("author")))
                .thenReturn(Mono.just(new ListResult<>(1, 10, 1, List.of())));
        when(userService.getUserOrGhost("author")).thenReturn(Mono.just(source));
        when(presentation.present(source)).thenReturn(Mono.just(translated));

        var request = MockServerRequest.builder()
                .uri(URI.create("/authors/author"))
                .pathVariable("name", "author")
                .build();
        authorPostsRouteFactory
                .handlerFunction()
                .handle(request)
                .cast(RenderingResponse.class)
                .doOnNext(response -> assertThat(response.model().get(ModelConst.RESOURCE_REFERENCE))
                        .isEqualTo(Ref.of("author", GroupVersionKind.fromExtension(User.class))))
                .flatMap(response -> ((Mono<?>) response.model().get("author")).cast(UserVo.class))
                .contextWrite(ctx -> ctx.put(LocalizationContext.class, context))
                .as(StepVerifier::create)
                .assertNext(vo -> {
                    assertThat(vo.getSpec().getDisplayName()).isEqualTo("Author");
                    assertThat(vo.getSpec().getPassword()).isEqualTo("[PROTECTED]");
                    assertThat(vo.getMetadata().getName()).isEqualTo("author");
                })
                .verifyComplete();
        assertThat(source.getSpec().getDisplayName()).isEqualTo("原作者");
    }

    @Test
    void shouldReturnNotFoundIfAuthorHasNoPublishedPosts() {
        when(postFinder.listByOwner(anyInt(), anyInt(), eq("fake-user")))
                .thenReturn(Mono.just(new ListResult<>(1, 10, 0, List.of())));

        RouterFunction<ServerResponse> routerFunction = authorPostsRouteFactory.create(null);
        WebTestClient webClient = getWebTestClient(routerFunction);

        webClient.get().uri("/authors/fake-user").exchange().expectStatus().isNotFound();
    }

    @Test
    void shouldUseGhostIfAuthorWasDeleted() {
        when(postFinder.listByOwner(eq(1), anyInt(), eq("deleted-user")))
                .thenReturn(Mono.just(new ListResult<>(1, 10, 1, List.of())));
        when(userService.getUserOrGhost("deleted-user")).thenReturn(Mono.just(createUser("ghost")));

        RouterFunction<ServerResponse> routerFunction = authorPostsRouteFactory.create(null);
        WebTestClient webClient = getWebTestClient(routerFunction);

        webClient.get().uri("/authors/deleted-user").exchange().expectStatus().isOk();

        StepVerifier.create(authorPostsRouteFactory.getByName("deleted-user"))
                .assertNext(userVo -> assertThat(userVo.getMetadata().getName()).isEqualTo("ghost"))
                .verifyComplete();
    }

    private static User createUser(String name) {
        var user = new User();
        var metadata = new Metadata();
        metadata.setName(name);
        user.setMetadata(metadata);
        user.setSpec(new User.UserSpec());
        return user;
    }
}
