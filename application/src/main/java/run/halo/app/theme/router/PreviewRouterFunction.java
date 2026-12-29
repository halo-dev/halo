package run.halo.app.theme.router;

import java.security.Principal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;
import run.halo.app.content.PostService;
import run.halo.app.core.extension.content.Post;
import run.halo.app.core.extension.content.SinglePage;
import run.halo.app.core.user.service.RoleService;
import run.halo.app.extension.ReactiveExtensionClient;
import run.halo.app.infra.AnonymousUserConst;
import run.halo.app.infra.exception.NotFoundException;
import run.halo.app.security.authorization.AuthorityUtils;
import run.halo.app.theme.DefaultTemplateEnum;
import run.halo.app.theme.ViewNameResolver;
import run.halo.app.theme.dialect.HaloTrackerProcessor;
import run.halo.app.theme.finders.PostPublicQueryService;
import run.halo.app.theme.finders.SinglePageConversionService;
import run.halo.app.theme.finders.vo.PostVo;

/**
 * Preview router for previewing posts and single pages.
 *
 * @author guqing
 * @since 2.6.0
 */
@Component
@RequiredArgsConstructor
public class PreviewRouterFunction {
    static final String SNAPSHOT_NAME_PARAM = "snapshotName";
    static final String POST_VIEW_ROLE_NAME = "role-template-view-posts";
    static final String SINGLE_PAGE_VIEW_ROLE_NAME = "role-template-view-singlepages";

    private final ReactiveExtensionClient client;

    private final PostPublicQueryService postPublicQueryService;

    private final ViewNameResolver viewNameResolver;

    private final PostViewNameResolver postViewNameResolver;

    private final PostService postService;

    private final RoleService roleService;

    private final SinglePageConversionService singlePageConversionService;

    @Bean
    RouterFunction<ServerResponse> previewRouter() {
        return RouterFunctions.route()
                .GET("/preview/posts/{name}", this::previewPost)
                .GET("/preview/singlepages/{name}", this::previewSinglePage)
                .build();
    }

    private Mono<ServerResponse> previewPost(ServerRequest request) {
        final var name = request.pathVariable("name");
        return currentAuthenticatedUserName()
                .flatMap(principal -> client.fetch(Post.class, name))
                .flatMap(post -> canPreview(post.getStatusOrDefault().getContributors(), POST_VIEW_ROLE_NAME)
                        .flatMap(canPreview -> {
                            if (!canPreview) {
                                return Mono.error(new NotFoundException("Post not found."));
                            }
                            String snapshotName = request.queryParam(SNAPSHOT_NAME_PARAM)
                                    .orElse(post.getSpec().getHeadSnapshot());
                            return convertToPostVo(post, snapshotName);
                        }))
                .switchIfEmpty(Mono.error(() -> new NotFoundException("Post not found.")))
                .flatMap(postVo -> {
                    Map<String, Object> model = ModelMapUtils.postModel(postVo);
                    // Mark as preview mode for downstream view processing
                    request.exchange().getAttributes().put(HaloTrackerProcessor.SKIP_TRACKER, Boolean.TRUE);
                    return postViewNameResolver
                            .resolveViewNameOrDefault(request, postVo)
                            .flatMap(templateName -> ServerResponse.ok().render(templateName, model));
                });
    }

    private Mono<PostVo> convertToPostVo(Post post, String snapshotName) {
        return postPublicQueryService.convertToVo(post, snapshotName).doOnNext(postVo -> {
            // fake some attributes only for preview when they are not published
            Post.PostSpec spec = postVo.getSpec();
            if (spec.getPublishTime() == null) {
                spec.setPublishTime(Instant.now());
            }
            if (spec.getPublish() == null) {
                spec.setPublish(false);
            }
            Post.PostStatus status = postVo.getStatus();
            if (status == null) {
                status = new Post.PostStatus();
                postVo.setStatus(status);
            }
            if (status.getLastModifyTime() == null) {
                status.setLastModifyTime(Instant.now());
            }
        });
    }

    private Mono<ServerResponse> previewSinglePage(ServerRequest request) {
        final var name = request.pathVariable("name");
        return currentAuthenticatedUserName()
                .flatMap(principal -> client.fetch(SinglePage.class, name))
                .flatMap(singlePage -> canPreview(
                                singlePage.getStatusOrDefault().getContributors(), SINGLE_PAGE_VIEW_ROLE_NAME)
                        .flatMap(canPreview -> {
                            if (!canPreview) {
                                return Mono.error(new NotFoundException("Single page not found."));
                            }
                            String snapshotName = request.queryParam(SNAPSHOT_NAME_PARAM)
                                    .orElse(singlePage.getSpec().getHeadSnapshot());
                            return singlePageConversionService.convertToVo(singlePage, snapshotName);
                        }))
                .switchIfEmpty(Mono.error(() -> new NotFoundException("Single page not found.")))
                .doOnNext(pageVo -> {
                    // fake some attributes only for preview when they are not published
                    SinglePage.SinglePageSpec spec = pageVo.getSpec();
                    if (spec.getPublishTime() == null) {
                        spec.setPublishTime(Instant.now());
                    }
                    if (spec.getPublish() == null) {
                        spec.setPublish(false);
                    }
                    SinglePage.SinglePageStatus status = pageVo.getStatus();
                    if (status == null) {
                        status = new SinglePage.SinglePageStatus();
                        pageVo.setStatus(status);
                    }
                    if (status.getLastModifyTime() == null) {
                        status.setLastModifyTime(Instant.now());
                    }
                })
                .flatMap(singlePageVo -> {
                    Map<String, Object> model = ModelMapUtils.singlePageModel(singlePageVo);
                    // Mark as preview mode for downstream view processing
                    request.exchange().getAttributes().put(HaloTrackerProcessor.SKIP_TRACKER, Boolean.TRUE);
                    String template = singlePageVo.getSpec().getTemplate();
                    return viewNameResolver
                            .resolveViewNameOrDefault(request, template, DefaultTemplateEnum.SINGLE_PAGE.getValue())
                            .flatMap(viewName -> ServerResponse.ok().render(viewName, model));
                });
    }

    private Mono<Boolean> canPreview(List<String> contributors, String viewRoleName) {
        Set<String> contributorNames = contributors == null
                ? Set.of()
                : contributors.stream().filter(Objects::nonNull).collect(Collectors.toSet());
        return ReactiveSecurityContextHolder.getContext()
                .map(SecurityContext::getAuthentication)
                .filter(authentication -> !AnonymousUserConst.isAnonymousUser(authentication.getName()))
                .flatMap(authentication -> {
                    if (contributorNames.contains(authentication.getName())) {
                        return Mono.just(true);
                    }
                    var roles = AuthorityUtils.authoritiesToRoles(authentication.getAuthorities());
                    return roleService.contains(roles, Set.of(viewRoleName));
                })
                .defaultIfEmpty(false);
    }

    Mono<String> currentAuthenticatedUserName() {
        return ReactiveSecurityContextHolder.getContext()
                .map(SecurityContext::getAuthentication)
                .map(Principal::getName)
                .filter(name -> !AnonymousUserConst.isAnonymousUser(name));
    }
}
