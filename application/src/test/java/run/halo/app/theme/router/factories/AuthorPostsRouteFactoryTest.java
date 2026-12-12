package run.halo.app.theme.router.factories;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import run.halo.app.core.extension.User;
import run.halo.app.core.user.service.UserService;
import run.halo.app.extension.ListResult;
import run.halo.app.extension.Metadata;
import run.halo.app.theme.finders.PostFinder;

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

    @InjectMocks
    AuthorPostsRouteFactory authorPostsRouteFactory;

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
