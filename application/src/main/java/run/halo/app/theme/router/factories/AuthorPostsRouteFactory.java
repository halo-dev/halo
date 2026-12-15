package run.halo.app.theme.router.factories;

import static org.springframework.web.reactive.function.server.RequestPredicates.GET;
import static org.springframework.web.reactive.function.server.RequestPredicates.accept;
import static run.halo.app.theme.router.PageUrlUtils.totalPage;

import java.util.Map;
import lombok.AllArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.server.*;
import org.springframework.web.server.i18n.LocaleContextResolver;
import reactor.core.publisher.Mono;
import run.halo.app.core.extension.User;
import run.halo.app.core.user.service.UserService;
import run.halo.app.extension.GroupVersionKind;
import run.halo.app.extension.Ref;
import run.halo.app.infra.SystemConfigFetcher;
import run.halo.app.infra.SystemSetting;
import run.halo.app.infra.exception.NotFoundException;
import run.halo.app.localization.ResourcePresentationService;
import run.halo.app.theme.DefaultTemplateEnum;
import run.halo.app.theme.finders.PostFinder;
import run.halo.app.theme.finders.vo.ListedPostVo;
import run.halo.app.theme.finders.vo.UserVo;
import run.halo.app.theme.router.ModelConst;
import run.halo.app.theme.router.PageUrlUtils;
import run.halo.app.theme.router.TitleVisibilityIdentifyCalculator;
import run.halo.app.theme.router.UrlContextListResult;

/**
 * The {@link AuthorPostsRouteFactory} for generate {@link RouterFunction} specific to the template <code>index.html
 * </code>.
 *
 * @author guqing
 * @since 2.0.0
 */
@Component
@AllArgsConstructor
public class AuthorPostsRouteFactory implements RouteFactory {

    private final PostFinder postFinder;
    private final UserService userService;
    private final ResourcePresentationService presentation;
    private SystemConfigFetcher environmentFetcher;

    private final TitleVisibilityIdentifyCalculator titleVisibilityIdentifyCalculator;

    private final LocaleContextResolver localeContextResolver;

    @Override
    public RouterFunction<ServerResponse> create(String pattern) {
        return RouterFunctions.route(
                GET("/authors/{name}")
                        .or(GET("/authors/{name}/page/{page:\\d+}"))
                        .and(accept(MediaType.TEXT_HTML)),
                handlerFunction());
    }

    HandlerFunction<ServerResponse> handlerFunction() {
        return request -> {
            String name = request.pathVariable("name");
            return postList(request, name).flatMap(posts -> {
                if (posts.getTotal() <= 0) {
                    return Mono.error(new NotFoundException("Author page not found."));
                }
                return ServerResponse.ok()
                        .render(
                                DefaultTemplateEnum.AUTHOR.getValue(),
                                Map.of(
                                        "name",
                                        name,
                                        "author",
                                        getByName(name),
                                        "posts",
                                        posts,
                                        ModelConst.TEMPLATE_ID,
                                        DefaultTemplateEnum.AUTHOR.getValue(),
                                        ModelConst.RESOURCE_REFERENCE,
                                        Ref.of(name, GroupVersionKind.fromExtension(User.class))));
            });
        };
    }

    private Mono<UrlContextListResult<ListedPostVo>> postList(ServerRequest request, String name) {
        String path = request.path();
        int pageNum = pageNumInPathVariable(request);
        return configuredPageSize(environmentFetcher, SystemSetting.Post::getAuthorPageSize)
                .flatMap(pageSize -> postFinder.listByOwner(pageNum, pageSize, name))
                .doOnNext(list -> {
                    list.getItems().forEach(listedPostVo -> {
                        listedPostVo
                                .getSpec()
                                .setTitle(titleVisibilityIdentifyCalculator.calculateTitle(
                                        listedPostVo.getSpec().getTitle(),
                                        listedPostVo.getSpec().getVisible(),
                                        localeContextResolver
                                                .resolveLocaleContext(request.exchange())
                                                .getLocale()));
                    });
                })
                .map(list -> new UrlContextListResult.Builder<ListedPostVo>()
                        .listResult(list)
                        .nextUrl(PageUrlUtils.nextPageUrl(path, totalPage(list)))
                        .prevUrl(PageUrlUtils.prevPageUrl(path))
                        .build());
    }

    Mono<UserVo> getByName(String name) {
        return userService.getUserOrGhost(name).flatMap(presentation::present).map(UserVo::from);
    }
}
