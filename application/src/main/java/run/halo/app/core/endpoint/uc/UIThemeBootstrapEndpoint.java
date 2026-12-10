package run.halo.app.core.endpoint.uc;

import static org.springdoc.core.fn.builders.apiresponse.Builder.responseBuilder;
import static org.springdoc.core.fn.builders.parameter.Builder.parameterBuilder;

import io.swagger.v3.oas.annotations.enums.ParameterIn;
import lombok.RequiredArgsConstructor;
import org.springdoc.webflux.core.fn.SpringdocRouteBuilder;
import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import org.springframework.web.server.ServerWebInputException;
import reactor.core.publisher.Mono;
import run.halo.app.core.extension.endpoint.CustomEndpoint;
import run.halo.app.extension.GroupVersion;
import run.halo.app.infra.ui.UIThemeBootstrap;
import run.halo.app.infra.ui.UIThemeService;

/** Returns the theme configuration and resolved tokens for the current user. */
@Component
@RequiredArgsConstructor
class UIThemeBootstrapEndpoint implements CustomEndpoint {

    private final AuthenticationTrustResolver trustResolver = new AuthenticationTrustResolverImpl();

    private final UIThemeService uiThemeService;

    @Override
    public RouterFunction<ServerResponse> endpoint() {
        var tag = "UIThemeV1alpha1Uc";
        return SpringdocRouteBuilder.route()
                .GET(
                        "/ui-themes/bootstrap",
                        this::getBootstrap,
                        builder -> builder.operationId("getUIThemeBootstrap")
                                .tag(tag)
                                .description("Get the UI theme configuration and resolved tokens for a surface.")
                                .parameter(parameterBuilder()
                                        .in(ParameterIn.QUERY)
                                        .name("surface")
                                        .description("UI surface, `console` or `uc`.")
                                        .implementation(String.class)
                                        .required(false))
                                .parameter(parameterBuilder()
                                        .in(ParameterIn.QUERY)
                                        .name("includeThemes")
                                        .description("Whether to include the selectable theme descriptors.")
                                        .implementation(Boolean.class)
                                        .required(false))
                                .response(responseBuilder().implementation(UIThemeBootstrap.class)))
                .build();
    }

    private Mono<ServerResponse> getBootstrap(ServerRequest request) {
        var surface = request.queryParam("surface").orElse("console");
        if (!"console".equals(surface) && !"uc".equals(surface)) {
            return Mono.error(new ServerWebInputException("Unsupported UI surface: " + surface));
        }
        var includeThemes =
                request.queryParam("includeThemes").map(Boolean::parseBoolean).orElse(false);
        return currentUsername()
                .flatMap(username -> uiThemeService.getBootstrap(surface, username, includeThemes))
                .flatMap(bootstrap -> ServerResponse.ok().bodyValue(bootstrap));
    }

    private Mono<String> currentUsername() {
        return ReactiveSecurityContextHolder.getContext()
                .mapNotNull(SecurityContext::getAuthentication)
                .filter(trustResolver::isAuthenticated)
                .map(Authentication::getName)
                .defaultIfEmpty("");
    }

    @Override
    public GroupVersion groupVersion() {
        return GroupVersion.parseAPIVersion("uc.api.halo.run/v1alpha1");
    }
}
