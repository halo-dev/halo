package run.halo.app.content.comment;

import static org.springdoc.core.fn.builders.parameter.Builder.parameterBuilder;
import static org.springframework.data.domain.Sort.Order.desc;
import static run.halo.app.extension.index.query.Queries.contains;
import static run.halo.app.extension.index.query.Queries.equal;
import static run.halo.app.extension.index.query.Queries.greaterThan;
import static run.halo.app.extension.index.query.Queries.or;

import io.swagger.v3.oas.annotations.enums.ParameterIn;
import java.util.Optional;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;
import org.springdoc.core.fn.builders.operation.Builder;
import org.springframework.data.domain.Sort;
import org.springframework.web.reactive.function.server.ServerRequest;
import run.halo.app.core.extension.User;
import run.halo.app.core.extension.content.Comment;
import run.halo.app.extension.ListOptions;
import run.halo.app.extension.router.IListRequest;
import run.halo.app.extension.router.QueryParamBuildUtil;
import run.halo.app.extension.router.SortableRequest;

/**
 * Query criteria for comment list.
 *
 * @author guqing
 * @since 2.0.0
 */
public class CommentQuery extends SortableRequest {

    public CommentQuery(ServerRequest request) {
        super(request.exchange());
    }

    public @Nullable String getKeyword() {
        return queryParams.getFirst("keyword");
    }

    public @Nullable String getOwnerKind() {
        return queryParams.getFirst("ownerKind");
    }

    /** Approval state filter: {@code true} for approved comments, {@code false} for pending. */
    public @Nullable String getApproved() {
        return queryParams.getFirst("approved");
    }

    public @Nullable String getOwnerName() {
        return queryParams.getFirst("ownerName");
    }

    @Override
    public Sort getSort() {
        // set default sort by last reply time
        return super.getSort().and(Sort.by(desc("status.lastReplyTime")));
    }

    /** Convert to list options. */
    @Override
    public ListOptions toListOptions() {
        return toListOptions(getApproved());
    }

    /**
     * Convert to list options without applying the approval state filter.
     *
     * <p>Status counts apply their own approval filters, so a request approval filter must not narrow the base result
     * set.
     *
     * @return list options without an approval state filter
     */
    public ListOptions toListOptionsWithoutApproved() {
        return toListOptions(null);
    }

    /**
     * Convert to list options with the given approval state filter.
     *
     * <p>When {@code approved} is {@code false}, comments having pending replies are also included, matching the
     * comment list.
     *
     * @param approved approval state filter
     * @return list options with the given approval state filter
     */
    public ListOptions toListOptionsWithApproved(String approved) {
        return toListOptions(approved);
    }

    private ListOptions toListOptions(@Nullable String approved) {
        var builder = ListOptions.builder(super.toListOptions());

        Optional.ofNullable(getKeyword())
                .filter(StringUtils::isNotBlank)
                .ifPresent(keyword -> builder.andQuery(contains("spec.raw", keyword)));

        Optional.ofNullable(approved)
                .filter(value -> "true".equals(value) || "false".equals(value))
                .ifPresent(approvedValue -> {
                    var pendingCommentQuery = equal("spec.approved", approvedValue);
                    if (Boolean.parseBoolean(approvedValue)) {
                        builder.andQuery(pendingCommentQuery);
                    } else {
                        // also match comments having pending replies, so that the whole tree
                        // containing a pending reply is listed when filtering by pending review
                        builder.andQuery(or(pendingCommentQuery, greaterThan("status.pendingReplyCount", "0")));
                    }
                });

        Optional.ofNullable(getOwnerName()).filter(StringUtils::isNotBlank).ifPresent(ownerName -> {
            var ownerKind = Optional.ofNullable(getOwnerKind())
                    .filter(StringUtils::isNotBlank)
                    .orElse(User.KIND);
            builder.andQuery(equal("spec.owner", Comment.CommentOwner.ownerIdentity(ownerKind, ownerName)));
        });

        return builder.build();
    }

    public static void buildParameters(Builder builder) {
        IListRequest.buildParameters(builder);
        builder.parameter(QueryParamBuildUtil.sortParameter())
                .parameter(parameterBuilder()
                        .in(ParameterIn.QUERY)
                        .name("keyword")
                        .description("Keyword used to match the raw comment text.")
                        .implementation(String.class))
                .parameter(parameterBuilder()
                        .in(ParameterIn.QUERY)
                        .name("approved")
                        .description("Approval state filter. When false, comments with pending replies "
                                + "are also included.")
                        .implementation(String.class))
                .parameter(parameterBuilder()
                        .in(ParameterIn.QUERY)
                        .name("ownerKind")
                        .description("Kind of the commenter identity. Defaults to User when ownerName is provided.")
                        .implementation(String.class))
                .parameter(parameterBuilder()
                        .in(ParameterIn.QUERY)
                        .name("ownerName")
                        .description("Name of the commenter identity to filter by.")
                        .implementation(String.class));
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
                        .name("keyword")
                        .description("Keyword used to match the raw comment text.")
                        .implementation(String.class))
                .parameter(parameterBuilder()
                        .in(ParameterIn.QUERY)
                        .name("ownerKind")
                        .description("Kind of the commenter identity. Defaults to User when ownerName is provided.")
                        .implementation(String.class))
                .parameter(parameterBuilder()
                        .in(ParameterIn.QUERY)
                        .name("ownerName")
                        .description("Name of the commenter identity to filter by.")
                        .implementation(String.class));
    }
}
