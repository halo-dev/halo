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
import org.apache.commons.lang3.StringUtils;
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
import run.halo.app.extension.Metadata;
import run.halo.app.notification.UserNotificationQuery;
import run.halo.app.notification.UserNotificationService;
import run.halo.app.notification.UserNotificationStats;
import run.halo.app.notification.store.NotificationRecord;

/**
 * Legacy notification endpoint for authenticated users, backed by the dedicated {@code notifications} table.
 *
 * @author guqing
 * @since 2.10.0
 * @deprecated since 2.28.0, use {@link UcNotificationEndpoint} ({@code /apis/uc.api.notification.halo.run/v1beta1})
 *     instead.
 */
@Component
@RequiredArgsConstructor
@Deprecated(since = "2.28.0", forRemoval = true)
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
                            .deprecated(true)
                            .description(
                                    "List notifications for the authenticated user. "
                                            + "Deprecated in favor of GET /apis/uc.api.notification.halo.run/v1beta1/notifications.")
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
                                .deprecated(true)
                                .description(
                                        "Get the specified notification. "
                                                + "Deprecated in favor of GET /apis/uc.api.notification.halo.run/v1beta1/notifications/{name}.")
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
                            .deprecated(true)
                            .description(
                                    "Get unread and read notification counts for the authenticated user. "
                                            + "Deprecated in favor of GET /apis/uc.api.notification.halo.run/v1beta1/notifications/-/stats.")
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
                                .deprecated(true)
                                .description(
                                        "Mark the specified notification as read. "
                                                + "Deprecated in favor of PUT /apis/uc.api.notification.halo.run/v1beta1/notifications/{name}/read.")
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
                                .deprecated(true)
                                .description(
                                        "Mark the specified notifications as read. "
                                                + "Deprecated in favor of PUT /apis/uc.api.notification.halo.run/v1beta1/notifications/-/read.")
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
                                .deprecated(true)
                                .description(
                                        "Mark all notifications as read. "
                                                + "Deprecated in favor of PUT /apis/uc.api.notification.halo.run/v1beta1/notifications/-/read-all.")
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
                                .deprecated(true)
                                .description(
                                        "Delete all notifications matching the given field selector. "
                                                + "Deprecated in favor of DELETE /apis/uc.api.notification.halo.run/v1beta1/notifications.")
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
                                .deprecated(true)
                                .description(
                                        "Delete the specified notification. "
                                                + "Deprecated in favor of DELETE /apis/uc.api.notification.halo.run/v1beta1/notifications/{name}.")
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
                .map(UserNotificationEndpoint::toLegacyNotification)
                .flatMap(notification -> ServerResponse.ok().bodyValue(notification));
    }

    private Mono<ServerResponse> deleteAllNotifications(ServerRequest request) {
        var username = request.pathVariable("username");
        var query = new UserNotificationQuery(request.exchange(), username);
        return notificationService
                .deleteAllByUser(username, query.getUnread())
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
                .listByUser(username, query.getUnread(), null, query.toPageRequest())
                .map(result -> new ListResult<>(
                        result.getPage(),
                        result.getSize(),
                        result.getTotal(),
                        result.getItems().stream()
                                .map(UserNotificationEndpoint::toLegacyNotification)
                                .toList()))
                .flatMap(notifications -> ServerResponse.ok().bodyValue(notifications));
    }

    private Mono<ServerResponse> getNotification(ServerRequest request) {
        var username = request.pathVariable("username");
        var name = request.pathVariable("name");
        return notificationService
                .getByName(username, name)
                .map(UserNotificationEndpoint::toLegacyNotification)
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
                .map(UserNotificationEndpoint::toLegacyNotification)
                .flatMap(notification -> ServerResponse.ok().bodyValue(notification));
    }

    Mono<ServerResponse> markAllNotificationsAsRead(ServerRequest request) {
        var username = request.pathVariable("username");
        return notificationService
                .markAllAsRead(username)
                .then(Mono.defer(() -> ServerResponse.ok().bodyValue(List.of())));
    }

    Mono<ServerResponse> markNotificationsAsRead(ServerRequest request) {
        var username = request.pathVariable("username");
        return request.bodyToMono(MarkSpecifiedRequest.class)
                .flatMap(requestBody -> {
                    var names = requestBody.names() == null ? List.<String>of() : requestBody.names();
                    return notificationService
                            .markSpecifiedAsRead(username, names)
                            .thenReturn(names);
                })
                .flatMap(names -> ServerResponse.ok().bodyValue(names));
    }

    static Notification toLegacyNotification(NotificationRecord record) {
        var notification = new Notification();
        var metadata = new Metadata();
        metadata.setName(record.getName());
        metadata.setCreationTimestamp(record.getCreatedAt());
        notification.setMetadata(metadata);

        var spec = new Notification.NotificationSpec();
        spec.setRecipient(record.getRecipient());
        spec.setReason(StringUtils.defaultString(record.getReasonType()));
        spec.setTitle(record.getTitle());
        spec.setRawContent(StringUtils.defaultString(record.getRawContent()));
        spec.setHtmlContent(StringUtils.defaultString(record.getHtmlContent()));
        spec.setUnread(record.isUnread());
        spec.setLastReadAt(record.getLastReadAt());
        notification.setSpec(spec);
        return notification;
    }
}
