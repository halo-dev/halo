package run.halo.app.core.endpoint.console;

import static org.springdoc.core.fn.builders.apiresponse.Builder.responseBuilder;
import static org.springdoc.core.fn.builders.content.Builder.contentBuilder;
import static org.springdoc.core.fn.builders.parameter.Builder.parameterBuilder;
import static org.springdoc.core.fn.builders.requestbody.Builder.requestBodyBuilder;

import io.swagger.v3.oas.annotations.enums.ParameterIn;
import java.time.Instant;
import org.springdoc.core.fn.builders.schema.Builder;
import org.springdoc.webflux.core.fn.SpringdocRouteBuilder;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import org.springframework.web.server.ServerWebInputException;
import reactor.core.publisher.Mono;
import run.halo.app.content.comment.*;
import run.halo.app.core.extension.content.Comment;
import run.halo.app.core.extension.content.Reply;
import run.halo.app.core.extension.endpoint.CustomEndpoint;
import run.halo.app.extension.ListResult;
import run.halo.app.infra.utils.HaloUtils;
import run.halo.app.infra.utils.IpAddressUtils;

/**
 * Console endpoint for listing comments and creating comments or replies on behalf of console users.
 *
 * @author guqing
 * @since 2.0.0
 */
@Component
public class CommentEndpoint implements CustomEndpoint {

    private final CommentService commentService;
    private final ReplyService replyService;

    public CommentEndpoint(CommentService commentService, ReplyService replyService) {
        this.commentService = commentService;
        this.replyService = replyService;
    }

    @Override
    public RouterFunction<ServerResponse> endpoint() {
        final var tag = "CommentV1alpha1Console";
        return SpringdocRouteBuilder.route()
                .GET("comments", this::listComments, builder -> {
                    builder.operationId("ListComments")
                            .description("List comments with pagination, sorting, keyword, and commenter filters.")
                            .tag(tag)
                            .response(responseBuilder()
                                    .implementation(ListResult.generateGenericClass(ListedComment.class)));
                    CommentQuery.buildParameters(builder);
                })
                .GET("comments/stats", this::getCommentStatusCounts, builder -> {
                    builder.operationId("GetCommentStatusCounts")
                            .description("Count comments by approval status with the same filters as the comment list.")
                            .tag(tag)
                            .response(responseBuilder().implementation(CommentStatusCounts.class));
                    CommentQuery.buildStatusCountsParameters(builder);
                })
                .POST(
                        "comments",
                        this::createComment,
                        builder -> builder.operationId("CreateComment")
                                .description("Create a comment for a subject. Console-created comments are created "
                                        + "through the comment service with request IP and user agent captured.")
                                .tag(tag)
                                .requestBody(requestBodyBuilder()
                                        .required(true)
                                        .content(contentBuilder()
                                                .mediaType(MediaType.APPLICATION_JSON_VALUE)
                                                .schema(Builder.schemaBuilder().implementation(CommentRequest.class))))
                                .response(responseBuilder().implementation(Comment.class)))
                .POST(
                        "comments/{name}/reply",
                        this::createReply,
                        builder -> builder.operationId("CreateReply")
                                .description("Create an approved reply under an existing comment.")
                                .tag(tag)
                                .parameter(parameterBuilder()
                                        .name("name")
                                        .description("metadata.name of the comment to reply to.")
                                        .in(ParameterIn.PATH)
                                        .required(true)
                                        .implementation(String.class))
                                .requestBody(requestBodyBuilder()
                                        .required(true)
                                        .content(contentBuilder()
                                                .mediaType(MediaType.APPLICATION_JSON_VALUE)
                                                .schema(Builder.schemaBuilder().implementation(ReplyRequest.class))))
                                .response(responseBuilder().implementation(Reply.class)))
                .PUT(
                        "comments/{name}/content",
                        this::updateContent,
                        builder -> builder.operationId("UpdateCommentContent")
                                .description(
                                        "Update only the body of an existing comment. Requires its current version.")
                                .tag(tag)
                                .parameter(parameterBuilder()
                                        .name("name")
                                        .in(ParameterIn.PATH)
                                        .required(true))
                                .requestBody(
                                        requestBodyBuilder().required(true).implementation(CommentContentRequest.class))
                                .response(responseBuilder().implementation(Comment.class)))
                .build();
    }

    Mono<ServerResponse> listComments(ServerRequest request) {
        CommentQuery commentQuery = new CommentQuery(request);
        return commentService
                .listComment(commentQuery)
                .flatMap(listedComments -> ServerResponse.ok().bodyValue(listedComments));
    }

    Mono<ServerResponse> getCommentStatusCounts(ServerRequest request) {
        return commentService
                .getStatusCounts(new CommentQuery(request))
                .flatMap(counts -> ServerResponse.ok().bodyValue(counts));
    }

    Mono<ServerResponse> createComment(ServerRequest request) {
        return request.bodyToMono(CommentRequest.class)
                .flatMap(commentRequest -> {
                    Comment comment = commentRequest.toComment();
                    comment.getSpec().setIpAddress(IpAddressUtils.getIpAddress(request));
                    comment.getSpec().setUserAgent(HaloUtils.userAgentFrom(request));
                    return commentService.create(comment);
                })
                .flatMap(comment -> ServerResponse.ok().bodyValue(comment));
    }

    Mono<ServerResponse> createReply(ServerRequest request) {
        String commentName = request.pathVariable("name");
        return request.bodyToMono(ReplyRequest.class)
                .flatMap(replyRequest -> {
                    Reply reply = replyRequest.toReply();
                    // Create via console without audit
                    reply.getSpec().setApproved(true);
                    reply.getSpec().setApprovedTime(Instant.now());
                    reply.getSpec().setIpAddress(IpAddressUtils.getIpAddress(request));
                    reply.getSpec().setUserAgent(HaloUtils.userAgentFrom(request));
                    // fix gh-2951
                    if (reply.getSpec().getHidden() == null) {
                        reply.getSpec().setHidden(false);
                    }
                    return replyService.create(commentName, reply);
                })
                .flatMap(comment -> ServerResponse.ok().bodyValue(comment));
    }

    Mono<ServerResponse> updateContent(ServerRequest request) {
        return request.bodyToMono(CommentContentRequest.class)
                .switchIfEmpty(Mono.error(new ServerWebInputException("Request body required.")))
                .flatMap(body -> commentService.updateContent(request.pathVariable("name"), body))
                .flatMap(updated -> ServerResponse.ok().bodyValue(updated));
    }
}
