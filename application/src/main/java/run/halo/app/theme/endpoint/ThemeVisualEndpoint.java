package run.halo.app.theme.endpoint;

import static org.springdoc.core.fn.builders.apiresponse.Builder.responseBuilder;
import static org.springdoc.core.fn.builders.parameter.Builder.parameterBuilder;
import static org.springdoc.core.fn.builders.requestbody.Builder.requestBodyBuilder;

import io.swagger.v3.oas.annotations.enums.ParameterIn;
import lombok.RequiredArgsConstructor;
import org.springdoc.webflux.core.fn.SpringdocRouteBuilder;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import org.springframework.web.server.ServerWebInputException;
import reactor.core.publisher.Mono;
import run.halo.app.core.extension.endpoint.CustomEndpoint;
import run.halo.app.theme.visual.SaveThemeVisualDocumentRequest;
import run.halo.app.theme.visual.ThemeVisualDetail;
import run.halo.app.theme.visual.ThemeVisualDocumentView;
import run.halo.app.theme.visual.ThemeVisualService;

/** Console endpoints for theme visual manifest and document editing. */
@Component
@RequiredArgsConstructor
public class ThemeVisualEndpoint implements CustomEndpoint {

    private final ThemeVisualService themeVisualService;

    @Override
    public RouterFunction<ServerResponse> endpoint() {
        var tag = "ThemeVisualV1alpha1Console";
        return SpringdocRouteBuilder.route()
                .GET(
                        "themes/{name}/visual",
                        this::fetchDetail,
                        builder -> builder.operationId("FetchThemeVisual")
                                .description("Fetch the theme visual manifest and templates.")
                                .tag(tag)
                                .parameter(themeNameParameter())
                                .response(responseBuilder().implementation(ThemeVisualDetail.class)))
                .GET(
                        "themes/{name}/visual/documents/{templateName}",
                        this::fetchDocument,
                        builder -> builder.operationId("FetchThemeVisualDocument")
                                .description("Fetch a theme visual document and its revision.")
                                .tag(tag)
                                .parameter(themeNameParameter())
                                .parameter(templateNameParameter())
                                .response(responseBuilder().implementation(ThemeVisualDocumentView.class)))
                .PUT(
                        "themes/{name}/visual/documents/{templateName}",
                        this::saveDocument,
                        builder -> builder.operationId("SaveThemeVisualDocument")
                                .description("Save a theme visual document with optimistic concurrency.")
                                .tag(tag)
                                .parameter(themeNameParameter())
                                .parameter(templateNameParameter())
                                .requestBody(requestBodyBuilder()
                                        .required(true)
                                        .implementation(SaveThemeVisualDocumentRequest.class))
                                .response(responseBuilder().implementation(ThemeVisualDocumentView.class)))
                .build();
    }

    private Mono<ServerResponse> fetchDetail(ServerRequest request) {
        return themeVisualService
                .getDetail(request.pathVariable("name"))
                .flatMap(detail -> ServerResponse.ok().bodyValue(detail));
    }

    private Mono<ServerResponse> fetchDocument(ServerRequest request) {
        return themeVisualService
                .getDocument(request.pathVariable("name"), request.pathVariable("templateName"))
                .flatMap(document -> ServerResponse.ok().bodyValue(document));
    }

    private Mono<ServerResponse> saveDocument(ServerRequest request) {
        return request.bodyToMono(SaveThemeVisualDocumentRequest.class)
                .switchIfEmpty(Mono.error(new ServerWebInputException("Required request body is missing.")))
                .flatMap(body -> themeVisualService.saveDocument(
                        request.pathVariable("name"), request.pathVariable("templateName"), body))
                .flatMap(document -> ServerResponse.ok().bodyValue(document));
    }

    private static org.springdoc.core.fn.builders.parameter.Builder themeNameParameter() {
        return parameterBuilder()
                .in(ParameterIn.PATH)
                .name("name")
                .description("metadata.name of the theme.")
                .required(true);
    }

    private static org.springdoc.core.fn.builders.parameter.Builder templateNameParameter() {
        return parameterBuilder()
                .in(ParameterIn.PATH)
                .name("templateName")
                .description("Name of the visual template.")
                .required(true);
    }
}
