package run.halo.app.notification.endpoint;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;
import static org.springdoc.core.fn.builders.apiresponse.Builder.responseBuilder;
import static org.springdoc.core.fn.builders.content.Builder.contentBuilder;
import static org.springdoc.core.fn.builders.parameter.Builder.parameterBuilder;
import static org.springdoc.core.fn.builders.requestbody.Builder.requestBodyBuilder;

import io.swagger.v3.oas.annotations.enums.ParameterIn;
import io.swagger.v3.oas.annotations.media.Schema;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.jspecify.annotations.Nullable;
import org.springdoc.core.fn.builders.schema.Builder;
import org.springdoc.webflux.core.fn.SpringdocRouteBuilder;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebInputException;
import reactor.core.publisher.Mono;
import run.halo.app.core.extension.endpoint.CustomEndpoint;
import run.halo.app.core.extension.endpoint.SortResolver;
import run.halo.app.extension.GroupVersion;
import run.halo.app.extension.ListResult;
import run.halo.app.extension.PageRequestImpl;
import run.halo.app.notification.UserNotificationService;
import run.halo.app.notification.UserNotificationStats;

/**
 * User Center (UC) notification endpoint for the authenticated user (v1beta1).
 *
 * @since 2.28.0
 */
@Component
@RequiredArgsConstructor
public class UcNotificationEndpoint implements CustomEndpoint {

    private static final String TAG = "NotificationV1beta1Uc";
    static final int DEFAULT_PAGE = 1;
    static final int DEFAULT_PAGE_SIZE = 20;
    static final int MAX_PAGE_SIZE = PageRequestImpl.MAX_SIZE;
    static final int MAX_BATCH_NAMES = 500;

    private final AuthenticationTrustResolver trustResolver = new AuthenticationTrustResolverImpl();
    private final UserNotificationService notificationService;

    @Override
    public RouterFunction<ServerResponse> endpoint() {
        return SpringdocRouteBuilder.route()
                .GET(
                        "/notifications",
                        this::listNotifications,
                        builder -> builder.operationId("ListMyNotifications")
                                .description("List notifications for the current authenticated user.")
                                .tag(TAG)
                                .parameter(parameterBuilder()
                                        .in(ParameterIn.QUERY)
                                        .name("unread")
                                        .description("Filter by unread state.")
                                        .implementation(Boolean.class)
                                        .required(false))
                                .parameter(parameterBuilder()
                                        .in(ParameterIn.QUERY)
                                        .name("reasonType")
                                        .description("Filter by reason type.")
                                        .implementation(String.class)
                                        .required(false))
                                .parameter(parameterBuilder()
                                        .in(ParameterIn.QUERY)
                                        .name("page")
                                        .description("Page number, starts from 1.")
                                        .implementation(Integer.class)
                                        .required(false))
                                .parameter(parameterBuilder()
                                        .in(ParameterIn.QUERY)
                                        .name("size")
                                        .description("Page size.")
                                        .implementation(Integer.class)
                                        .required(false))
                                .parameter(parameterBuilder()
                                        .in(ParameterIn.QUERY)
                                        .name("sort")
                                        .description("Sort criteria, e.g. createdAt,desc.")
                                        .implementationArray(String.class)
                                        .required(false))
                                .response(responseBuilder()
                                        .implementation(ListResult.generateGenericClass(UserNotification.class))))
                .GET(
                        "/notifications/-/stats",
                        this::getNotificationStats,
                        builder -> builder.operationId("GetMyNotificationStats")
                                .description(
                                        "Get unread and read notification counts for the current authenticated user.")
                                .tag(TAG)
                                .response(responseBuilder().implementation(UserNotificationStats.class)))
                .GET(
                        "/notifications/-/unread-count",
                        this::countUnreadNotifications,
                        builder -> builder.operationId("CountMyUnreadNotifications")
                                .description("Count unread notifications for the current authenticated user.")
                                .tag(TAG)
                                .response(responseBuilder().implementation(UnreadCountResponse.class)))
                .GET(
                        "/notifications/{name}",
                        this::getNotification,
                        builder -> builder.operationId("GetMyNotification")
                                .description("Get a specific notification for the current authenticated user.")
                                .tag(TAG)
                                .parameter(parameterBuilder()
                                        .in(ParameterIn.PATH)
                                        .name("name")
                                        .description("Notification identifier")
                                        .required(true))
                                .response(responseBuilder().implementation(UserNotification.class)))
                .PUT(
                        "/notifications/-/read",
                        this::markSpecifiedAsRead,
                        builder -> builder.operationId("MarkMyNotificationsAsRead")
                                .description("Mark specified notifications as read.")
                                .tag(TAG)
                                .requestBody(requestBodyBuilder()
                                        .required(true)
                                        .content(contentBuilder()
                                                .mediaType(MediaType.APPLICATION_JSON_VALUE)
                                                .schema(Builder.schemaBuilder().implementation(MarkReadRequest.class))))
                                .response(responseBuilder().implementation(UpdatedCountResponse.class)))
                .PUT(
                        "/notifications/-/read-all",
                        this::markAllAsRead,
                        builder -> builder.operationId("MarkAllMyNotificationsAsRead")
                                .description("Mark all unread notifications as read.")
                                .tag(TAG)
                                .response(responseBuilder().implementation(UpdatedCountResponse.class)))
                .PUT(
                        "/notifications/{name}/read",
                        this::markAsRead,
                        builder -> builder.operationId("MarkMyNotificationAsRead")
                                .description("Mark a specific notification as read.")
                                .tag(TAG)
                                .parameter(parameterBuilder()
                                        .in(ParameterIn.PATH)
                                        .name("name")
                                        .description("Notification identifier")
                                        .required(true))
                                .response(responseBuilder().implementation(UserNotification.class)))
                .DELETE(
                        "/notifications/{name}",
                        this::deleteNotification,
                        builder -> builder.operationId("DeleteMyNotification")
                                .description("Delete a specific notification.")
                                .tag(TAG)
                                .parameter(parameterBuilder()
                                        .in(ParameterIn.PATH)
                                        .name("name")
                                        .description("Notification identifier")
                                        .required(true))
                                .response(responseBuilder().implementation(UserNotification.class)))
                .DELETE(
                        "/notifications",
                        this::deleteNotifications,
                        builder -> builder.operationId("DeleteMyNotifications")
                                .description("Delete all notifications matching the optional unread filter.")
                                .tag(TAG)
                                .parameter(parameterBuilder()
                                        .in(ParameterIn.QUERY)
                                        .name("unread")
                                        .description("Optional filter by unread state.")
                                        .implementation(Boolean.class)
                                        .required(false))
                                .response(responseBuilder().implementation(DeletedCountResponse.class)))
                .build();
    }

    @Override
    public GroupVersion groupVersion() {
        return GroupVersion.parseAPIVersion("uc.api.notification.halo.run/v1beta1");
    }

    private Mono<ServerResponse> listNotifications(ServerRequest request) {
        return currentUsername().flatMap(username -> {
            Boolean unread = parseOptionalBoolean("unread", request.queryParam("unread"));
            String reasonType = request.queryParam("reasonType")
                    .filter(StringUtils::isNotBlank)
                    .orElse(null);
            int page = parsePositiveInt("page", request.queryParam("page"), DEFAULT_PAGE);
            int size = Math.min(parsePositiveInt("size", request.queryParam("size"), DEFAULT_PAGE_SIZE), MAX_PAGE_SIZE);
            Sort sort = SortResolver.defaultInstance.resolve(request.exchange());
            var pageRequest = PageRequestImpl.of(page, size, sort);
            return notificationService
                    .listByUser(username, unread, reasonType, pageRequest)
                    .map(result -> new ListResult<>(
                            result.getPage(),
                            result.getSize(),
                            result.getTotal(),
                            result.getItems().stream()
                                    .map(UserNotification::from)
                                    .toList()))
                    .flatMap(result -> ServerResponse.ok().bodyValue(result));
        });
    }

    private Mono<ServerResponse> getNotificationStats(ServerRequest request) {
        return currentUsername()
                .flatMap(notificationService::getStatsByUser)
                .flatMap(stats -> ServerResponse.ok().bodyValue(stats));
    }

    private Mono<ServerResponse> countUnreadNotifications(ServerRequest request) {
        return currentUsername()
                .flatMap(notificationService::countUnreadByUser)
                .flatMap(count -> ServerResponse.ok().bodyValue(new UnreadCountResponse(count)));
    }

    private Mono<ServerResponse> getNotification(ServerRequest request) {
        var name = request.pathVariable("name");
        return currentUsername()
                .flatMap(username -> notificationService.getByName(username, name))
                .map(UserNotification::from)
                .flatMap(notification -> ServerResponse.ok().bodyValue(notification));
    }

    private Mono<ServerResponse> markAsRead(ServerRequest request) {
        var name = request.pathVariable("name");
        return currentUsername()
                .flatMap(username -> notificationService.markAsRead(username, name))
                .map(UserNotification::from)
                .flatMap(notification -> ServerResponse.ok().bodyValue(notification));
    }

    private Mono<ServerResponse> markSpecifiedAsRead(ServerRequest request) {
        return currentUsername()
                .flatMap(username -> request.bodyToMono(MarkReadRequest.class)
                        .switchIfEmpty(Mono.error(() -> new ServerWebInputException("Request body is required.")))
                        .flatMap(body -> {
                            if (body.names() == null) {
                                return Mono.error(new ServerWebInputException("Field 'names' is required."));
                            }
                            if (body.names().size() > MAX_BATCH_NAMES) {
                                return Mono.error(new ServerWebInputException(
                                        "Field 'names' must not exceed " + MAX_BATCH_NAMES + " items."));
                            }
                            return notificationService.markSpecifiedAsRead(username, body.names());
                        }))
                .flatMap(updated -> ServerResponse.ok().bodyValue(new UpdatedCountResponse(updated)));
    }

    private Mono<ServerResponse> markAllAsRead(ServerRequest request) {
        return currentUsername()
                .flatMap(notificationService::markAllAsRead)
                .flatMap(updated -> ServerResponse.ok().bodyValue(new UpdatedCountResponse(updated)));
    }

    private Mono<ServerResponse> deleteNotification(ServerRequest request) {
        var name = request.pathVariable("name");
        return currentUsername()
                .flatMap(username -> notificationService.deleteByName(username, name))
                .map(UserNotification::from)
                .flatMap(notification -> ServerResponse.ok().bodyValue(notification));
    }

    private Mono<ServerResponse> deleteNotifications(ServerRequest request) {
        return currentUsername().flatMap(username -> {
            Boolean unread = parseOptionalBoolean("unread", request.queryParam("unread"));
            return notificationService
                    .deleteAllByUser(username, unread)
                    .flatMap(deleted -> ServerResponse.ok().bodyValue(new DeletedCountResponse(deleted)));
        });
    }

    private Mono<String> currentUsername() {
        return ReactiveSecurityContextHolder.getContext()
                .mapNotNull(SecurityContext::getAuthentication)
                .filter(trustResolver::isAuthenticated)
                .map(Authentication::getName)
                .switchIfEmpty(Mono.error(() -> new ResponseStatusException(
                        HttpStatus.FORBIDDEN, "Anonymous user is not allowed to access notifications.")));
    }

    private static @Nullable Boolean parseOptionalBoolean(String paramName, Optional<String> value) {
        if (value.isEmpty() || StringUtils.isBlank(value.get())) {
            return null;
        }
        var trimmed = value.get().trim();
        if ("true".equalsIgnoreCase(trimmed)) {
            return Boolean.TRUE;
        }
        if ("false".equalsIgnoreCase(trimmed)) {
            return Boolean.FALSE;
        }
        throw new ServerWebInputException("Invalid boolean value for query parameter '" + paramName + "': " + trimmed);
    }

    private static int parsePositiveInt(String paramName, Optional<String> value, int defaultValue) {
        if (value.isEmpty() || StringUtils.isBlank(value.get())) {
            return defaultValue;
        }
        var trimmed = value.get().trim();
        int parsed;
        try {
            parsed = Integer.parseInt(trimmed);
        } catch (NumberFormatException e) {
            throw new ServerWebInputException(
                    "Invalid integer value for query parameter '" + paramName + "': " + trimmed);
        }
        if (parsed <= 0) {
            throw new ServerWebInputException("Query parameter '" + paramName + "' must be positive, got: " + parsed);
        }
        return parsed;
    }

    public record MarkReadRequest(
            @Schema(requiredMode = REQUIRED) List<String> names) {}

    public record UnreadCountResponse(
            @Schema(requiredMode = REQUIRED) long unreadCount) {}

    public record UpdatedCountResponse(
            @Schema(requiredMode = REQUIRED) long updatedCount) {}

    public record DeletedCountResponse(
            @Schema(requiredMode = REQUIRED) long deletedCount) {}
}
