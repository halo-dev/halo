package run.halo.app.notification.endpoint;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;
import static org.springdoc.core.fn.builders.apiresponse.Builder.responseBuilder;
import static org.springdoc.core.fn.builders.content.Builder.contentBuilder;
import static org.springdoc.core.fn.builders.parameter.Builder.parameterBuilder;
import static org.springdoc.core.fn.builders.requestbody.Builder.requestBodyBuilder;

import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.function.Supplier;
import lombok.RequiredArgsConstructor;
import org.springdoc.core.fn.builders.schema.Builder;
import org.springdoc.webflux.core.fn.SpringdocRouteBuilder;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.server.RequestPredicates;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;
import run.halo.app.core.extension.endpoint.CustomEndpoint;
import run.halo.app.core.extension.notification.Notification;
import run.halo.app.extension.GroupVersion;
import run.halo.app.extension.ListResult;
import run.halo.app.notification.UserNotificationQuery;
import run.halo.app.notification.UserNotificationService;
import run.halo.app.notification.UserNotificationStats;

/**
 * Custom notification endpoint to managing notification for authenticated user.
 *
 * @author guqing
 * @since 2.10.0
 */
@Component
@RequiredArgsConstructor
public class UserNotificationEndpoint implements CustomEndpoint {

    private final UserNotificationService notificationService;

    @Override
    public RouterFunction<ServerResponse> endpoint() {
        return SpringdocRouteBuilder.route()
                .nest(RequestPredicates.path("/userspaces/{username}"), userspaceScopedApis())
                .build();
    }

    Supplier<RouterFunction<ServerResponse>> userspaceScopedApis() {
        var tag = "NotificationV1alpha1Uc";
        return () -> SpringdocRouteBuilder.route()
                .GET("/notifications", this::listNotification, builder -> {
                    builder.operationId("ListUserNotifications")
                            .description("List notifications for the authenticated user.")
                            .tag(tag)
                            .parameter(parameterBuilder()
                                    .in(ParameterIn.PATH)
                                    .name("username")
                                    .description("User metadata.name")
                                    .required(true))
                            .response(responseBuilder()
                                    .implementation(ListResult.generateGenericClass(Notification.class)));
                    UserNotificationQuery.buildParameters(builder);
                })
                .GET(
                        "/notifications/{name}",
                        this::getNotification,
                        builder -> builder.operationId("GetSpecifiedNotification")
                                .description("Get the specified notification.")
                                .tag(tag)
                                .parameter(parameterBuilder()
                                        .in(ParameterIn.PATH)
                                        .name("username")
                                        .description("User metadata.name")
                                        .required(true))
                                .parameter(parameterBuilder()
                                        .in(ParameterIn.PATH)
                                        .name("name")
                                        .description("Notification metadata.name")
                                        .required(true))
                                .response(responseBuilder().implementation(Notification.class)))
                .GET("/notifications/-/stats", this::getNotificationStats, builder -> {
                    builder.operationId("GetUserNotificationStats")
                            .description("Get unread and read notification counts for the authenticated user.")
                            .tag(tag)
                            .parameter(parameterBuilder()
                                    .in(ParameterIn.PATH)
                                    .name("username")
                                    .description("User metadata.name")
                                    .required(true))
                            .response(responseBuilder().implementation(UserNotificationStats.class));
                })
                .PUT(
                        "/notifications/{name}/mark-as-read",
                        this::markNotificationAsRead,
                        builder -> builder.operationId("MarkNotificationAsRead")
                                .description("Mark the specified notification as read.")
                                .tag(tag)
                                .parameter(parameterBuilder()
                                        .in(ParameterIn.PATH)
                                        .name("username")
                                        .description("User metadata.name")
                                        .required(true))
                                .parameter(parameterBuilder()
                                        .in(ParameterIn.PATH)
                                        .name("name")
                                        .description("Notification metadata.name")
                                        .required(true))
                                .response(responseBuilder().implementation(Notification.class)))
                .PUT(
                        "/notifications/-/mark-specified-as-read",
                        this::markNotificationsAsRead,
                        builder -> builder.operationId("MarkNotificationsAsRead")
                                .description("Mark the specified notifications as read.")
                                .tag(tag)
                                .parameter(parameterBuilder()
                                        .in(ParameterIn.PATH)
                                        .name("username")
                                        .description("User metadata.name")
                                        .required(true))
                                .requestBody(requestBodyBuilder()
                                        .required(true)
                                        .content(contentBuilder()
                                                .mediaType(MediaType.APPLICATION_JSON_VALUE)
                                                .schema(Builder.schemaBuilder()
                                                        .implementation(MarkSpecifiedRequest.class))))
                                .response(responseBuilder().implementationArray(String.class)))
                .PUT(
                        "/notifications/-/mark-all-as-read",
                        this::markAllNotificationsAsRead,
                        builder -> builder.operationId("MarkAllNotificationsAsRead")
                                .description("Mark all notifications as read.")
                                .tag(tag)
                                .parameter(parameterBuilder()
                                        .in(ParameterIn.PATH)
                                        .name("username")
                                        .description("User metadata.name")
                                        .required(true))
                                .response(responseBuilder().implementationArray(String.class)))
                .DELETE(
                        "/notifications",
                        this::deleteAllNotifications,
                        builder -> builder.operationId("DeleteAllNotifications")
                                .description("Delete all notifications matching the given field selector.")
                                .tag(tag)
                                .parameter(parameterBuilder()
                                        .in(ParameterIn.PATH)
                                        .name("username")
                                        .description("User metadata.name")
                                        .required(true))
                                .parameter(parameterBuilder()
                                        .in(ParameterIn.QUERY)
                                        .name("fieldSelector")
                                        .description("Field selector for filtering. e.g.: spec.unread=true")
                                        .required(false)
                                        .implementationArray(String.class))
                                .response(responseBuilder()
                                        .responseCode("200")
                                        .description("Notifications deleted successfully.")))
                .DELETE(
                        "/notifications/{name}",
                        this::deleteNotification,
                        builder -> builder.operationId("DeleteSpecifiedNotification")
                                .description("Delete the specified notification.")
                                .tag(tag)
                                .parameter(parameterBuilder()
                                        .in(ParameterIn.PATH)
                                        .name("username")
                                        .description("User metadata.name")
                                        .required(true))
                                .parameter(parameterBuilder()
                                        .in(ParameterIn.PATH)
                                        .name("name")
                                        .description("Notification metadata.name")
                                        .required(true))
                                .response(responseBuilder().implementation(Notification.class)))
                .build();
    }

    private Mono<ServerResponse> deleteNotification(ServerRequest request) {
        var name = request.pathVariable("name");
        var username = request.pathVariable("username");
        return notificationService
                .deleteByName(username, name)
                .flatMap(notification -> ServerResponse.ok().bodyValue(notification));
    }

    private Mono<ServerResponse> deleteAllNotifications(ServerRequest request) {
        var username = request.pathVariable("username");
        var query = new UserNotificationQuery(request.exchange(), username);
        return notificationService
                .deleteAllByUser(query)
                .then(ServerResponse.ok().build());
    }

    @Override
    public GroupVersion groupVersion() {
        return GroupVersion.parseAPIVersion("api.notification.halo.run/v1alpha1");
    }

    /**
     * Payload for marking multiple notifications as read.
     *
     * @param names notification {@code metadata.name} values to mark as read
     */
    record MarkSpecifiedRequest(
            @Schema(requiredMode = REQUIRED) List<String> names) {}

    private Mono<ServerResponse> listNotification(ServerRequest request) {
        var username = request.pathVariable("username");
        var query = new UserNotificationQuery(request.exchange(), username);
        return notificationService
                .listByUser(username, query)
                .flatMap(notifications -> ServerResponse.ok().bodyValue(notifications));
    }

    private Mono<ServerResponse> getNotification(ServerRequest request) {
        var username = request.pathVariable("username");
        var name = request.pathVariable("name");
        return notificationService
                .getByName(username, name)
                .flatMap(notification -> ServerResponse.ok().bodyValue(notification));
    }

    private Mono<ServerResponse> getNotificationStats(ServerRequest request) {
        var username = request.pathVariable("username");
        return notificationService
                .getStatsByUser(username)
                .flatMap(stats -> ServerResponse.ok().bodyValue(stats));
    }

    private Mono<ServerResponse> markNotificationAsRead(ServerRequest request) {
        var username = request.pathVariable("username");
        var name = request.pathVariable("name");
        return notificationService
                .markAsRead(username, name)
                .flatMap(notification -> ServerResponse.ok().bodyValue(notification));
    }

    Mono<ServerResponse> markAllNotificationsAsRead(ServerRequest request) {
        var username = request.pathVariable("username");
        return notificationService
                .markAllAsRead(username)
                .collectList()
                .flatMap(names -> ServerResponse.ok().bodyValue(names));
    }

    Mono<ServerResponse> markNotificationsAsRead(ServerRequest request) {
        var username = request.pathVariable("username");
        return request.bodyToMono(MarkSpecifiedRequest.class)
                .flatMapMany(requestBody -> notificationService.markSpecifiedAsRead(username, requestBody.names))
                .collectList()
                .flatMap(names -> ServerResponse.ok().bodyValue(names));
    }
}
