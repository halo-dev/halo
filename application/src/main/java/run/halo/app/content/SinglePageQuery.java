package run.halo.app.content;

import static org.springdoc.core.fn.builders.parameter.Builder.parameterBuilder;
import static run.halo.app.core.extension.content.Post.PostPhase.PENDING_APPROVAL;
import static run.halo.app.core.extension.content.SinglePage.PUBLISHED_LABEL;
import static run.halo.app.extension.index.query.Queries.*;
import static run.halo.app.extension.router.QueryParamBuildUtil.sortParameter;

import io.swagger.v3.oas.annotations.enums.ParameterIn;
import java.util.Optional;
import org.apache.commons.lang3.StringUtils;
import org.springdoc.core.fn.builders.operation.Builder;
import org.springframework.data.domain.Sort;
import org.springframework.web.reactive.function.server.ServerRequest;
import run.halo.app.core.extension.content.Post;
import run.halo.app.core.extension.content.SinglePage;
import run.halo.app.extension.ListOptions;
import run.halo.app.extension.router.IListRequest;
import run.halo.app.extension.router.SortableRequest;

/**
 * Query parameter for {@link SinglePage} list.
 *
 * @author guqing
 * @since 2.0.0
 */
public class SinglePageQuery extends SortableRequest {

    public SinglePageQuery(ServerRequest request) {
        super(request.exchange());
    }

    @Override
    public ListOptions toListOptions() {
        return toListOptions(true);
    }

    /**
     * Build list options without applying the publish phase filter.
     *
     * <p>Status counts apply their own publish status filters, so a user-supplied publish phase must not narrow the
     * base result set.
     *
     * @return a list options without publish phase filtering
     */
    public ListOptions toListOptionsWithoutPublishPhase() {
        return toListOptions(false);
    }

    private ListOptions toListOptions(boolean applyPublishPhase) {
        var builder = ListOptions.builder(super.toListOptions());

        Optional.ofNullable(queryParams.getFirst("keyword"))
                .filter(StringUtils::isNotBlank)
                .ifPresent(keyword -> builder.andQuery(or(
                        contains("spec.title", keyword),
                        contains("spec.slug", keyword),
                        contains("status.excerpt", keyword))));

        if (applyPublishPhase) {
            Optional.ofNullable(queryParams.getFirst("publishPhase"))
                    .filter(StringUtils::isNotBlank)
                    .map(Post.PostPhase::from)
                    .ifPresent(phase -> {
                        if (PENDING_APPROVAL.equals(phase)) {
                            builder.andQuery(equal("status.phase", phase.name()));
                        }
                        var labelSelector = builder.labelSelector();
                        Optional.of(phase)
                                .filter(Post.PostPhase.PUBLISHED::equals)
                                .ifPresentOrElse(
                                        published -> labelSelector.eq(PUBLISHED_LABEL, Boolean.TRUE.toString()),
                                        () -> labelSelector.notEq(PUBLISHED_LABEL, Boolean.TRUE.toString()));
                    });
        }

        Optional.ofNullable(queryParams.getFirst("visible"))
                .filter(StringUtils::isNotBlank)
                .map(Post.VisibleEnum::from)
                .ifPresent(visible -> builder.andQuery(equal("spec.visible", visible.name())));

        Optional.ofNullable(queryParams.get("contributor"))
                .filter(contributors -> !contributors.isEmpty())
                .ifPresent(contributors -> builder.andQuery(in("status.contributors", contributors)));

        return builder.build();
    }

    @Override
    public Sort getSort() {
        var sort = super.getSort();
        var orders = sort.stream()
                .map(order -> {
                    if ("creationTimestamp".equals(order.getProperty())) {
                        return order.withProperty("metadata.creationTimestamp");
                    }
                    if ("publishTime".equals(order.getProperty())) {
                        return order.withProperty("spec.publishTime");
                    }
                    return order;
                })
                .toList();
        return Sort.by(orders);
    }

    public static void buildParameters(Builder builder) {
        IListRequest.buildParameters(builder);
        builder.parameter(sortParameter())
                .parameter(parameterBuilder()
                        .in(ParameterIn.QUERY)
                        .name("contributor")
                        .description("Contributor user names used to filter single pages. A page matches when any "
                                + "listed contributor appears in status.contributors.")
                        .implementationArray(String.class)
                        .required(false))
                .parameter(parameterBuilder()
                        .in(ParameterIn.QUERY)
                        .name("publishPhase")
                        .description("Filter single pages by publish phase. Supported values follow PostPhase, such as "
                                + "DRAFT, PENDING_APPROVAL, PUBLISHED, or FAILED.")
                        .implementation(Post.PostPhase.class)
                        .required(false))
                .parameter(parameterBuilder()
                        .in(ParameterIn.QUERY)
                        .name("visible")
                        .description("Filter single pages by visibility, such as PUBLIC, INTERNAL, or PRIVATE.")
                        .implementation(Post.VisibleEnum.class)
                        .required(false))
                .parameter(parameterBuilder()
                        .in(ParameterIn.QUERY)
                        .name("keyword")
                        .description("Keyword used to match single page title, slug, or excerpt.")
                        .implementation(String.class)
                        .required(false));
    }

    public static void buildStatusCountsParameters(Builder builder) {
        builder.parameter(parameterBuilder()
                        .in(ParameterIn.QUERY)
                        .name("labelSelector")
                        .required(false)
                        .description("Label selector. e.g.: hidden!=true")
                        .implementationArray(String.class))
                .parameter(parameterBuilder()
                        .in(ParameterIn.QUERY)
                        .name("fieldSelector")
                        .required(false)
                        .description("Field selector. e.g.: metadata.name==halo")
                        .implementationArray(String.class))
                .parameter(parameterBuilder()
                        .in(ParameterIn.QUERY)
                        .name("contributor")
                        .description("Contributor user names used to filter single pages. A page matches when any "
                                + "listed contributor appears in status.contributors.")
                        .implementationArray(String.class)
                        .required(false))
                .parameter(parameterBuilder()
                        .in(ParameterIn.QUERY)
                        .name("visible")
                        .description("Filter single pages by visibility, such as PUBLIC, INTERNAL, or PRIVATE.")
                        .implementation(Post.VisibleEnum.class)
                        .required(false))
                .parameter(parameterBuilder()
                        .in(ParameterIn.QUERY)
                        .name("keyword")
                        .description("Keyword used to match single page title, slug, or excerpt.")
                        .implementation(String.class)
                        .required(false));
    }
}
