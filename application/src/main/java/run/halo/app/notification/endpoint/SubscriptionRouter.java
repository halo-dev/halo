package run.halo.app.notification.endpoint;

import static org.springdoc.core.fn.builders.apiresponse.Builder.responseBuilder;
import static org.springdoc.core.fn.builders.parameter.Builder.parameterBuilder;

import io.swagger.v3.oas.annotations.enums.ParameterIn;
import lombok.RequiredArgsConstructor;
import org.springdoc.webflux.core.fn.SpringdocRouteBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;
import run.halo.app.notification.NotificationUnsubscribeService;

/**
 * Public unsubscribe routes for notifications (v1beta1 stateless token + deprecated v1alpha1 compatibility route).
 *
 * @author guqing
 * @since 2.10.0
 */
@Component
@RequiredArgsConstructor
public class SubscriptionRouter {

    public static final String UNSUBSCRIBE_PATTERN =
            "/apis/api.notification.halo.run/v1alpha1/subscriptions/{name}/unsubscribe";

    public static final String V1BETA1_UNSUBSCRIBE_PATTERN = NotificationUnsubscribeService.UNSUBSCRIBE_PATH;

    private final NotificationUnsubscribeService unsubscribeService;

    @Bean
    RouterFunction<ServerResponse> notificationSubscriptionRouter() {
        final var legacyTag = "NotificationV1alpha1Public";
        final var v1beta1Tag = "NotificationV1beta1Public";
        return SpringdocRouteBuilder.route()
                .GET(
                        V1BETA1_UNSUBSCRIBE_PATTERN,
                        this::unsubscribeV1beta1,
                        builder -> builder.operationId("UnsubscribeNotification")
                                .tag(v1beta1Tag)
                                .description("Unsubscribe from a notification reason type using a signed token.")
                                .parameter(parameterBuilder()
                                        .in(ParameterIn.QUERY)
                                        .name("token")
                                        .description("Signed unsubscribe token")
                                        .required(true))
                                .response(responseBuilder().implementation(String.class)))
                .POST(
                        V1BETA1_UNSUBSCRIBE_PATTERN,
                        this::unsubscribeV1beta1,
                        builder -> builder.operationId("OneClickUnsubscribeNotification")
                                .tag(v1beta1Tag)
                                .description(
                                        "One-click unsubscribe from a notification reason type using a signed token.")
                                .parameter(parameterBuilder()
                                        .in(ParameterIn.QUERY)
                                        .name("token")
                                        .description("Signed unsubscribe token")
                                        .required(true))
                                .response(responseBuilder().implementation(String.class)))
                .GET(
                        UNSUBSCRIBE_PATTERN,
                        this::unsubscribeLegacy,
                        builder -> builder.operationId("Unsubscribe")
                                .deprecated(true)
                                .tag(legacyTag)
                                .description("Deprecated legacy unsubscribe endpoint. "
                                        + "Use GET /apis/api.notification.halo.run/v1beta1/unsubscribe instead.")
                                .parameter(parameterBuilder()
                                        .in(ParameterIn.PATH)
                                        .name("name")
                                        .description("Subscription name")
                                        .required(true))
                                .parameter(parameterBuilder()
                                        .in(ParameterIn.QUERY)
                                        .name("token")
                                        .description("Unsubscribe token")
                                        .required(true))
                                .response(responseBuilder().implementation(String.class)))
                .build();
    }

    Mono<ServerResponse> unsubscribeV1beta1(ServerRequest request) {
        var token = request.queryParam("token").orElse("");
        return unsubscribeService.unsubscribeByToken(token).flatMap(valid -> {
            if (!valid) {
                return ServerResponse.status(HttpStatus.BAD_REQUEST)
                        .contentType(MediaType.TEXT_PLAIN)
                        .bodyValue("Invalid unsubscribe token.");
            }
            return ServerResponse.ok().contentType(MediaType.TEXT_PLAIN).bodyValue("Unsubscribe successfully.");
        });
    }

    Mono<ServerResponse> unsubscribeLegacy(ServerRequest request) {
        return ServerResponse.ok().contentType(MediaType.TEXT_PLAIN).bodyValue("Unsubscribe successfully.");
    }
}
