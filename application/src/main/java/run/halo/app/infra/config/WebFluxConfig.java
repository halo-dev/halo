package run.halo.app.infra.config;

import static org.springframework.util.ResourceUtils.FILE_URL_PREFIX;
import static org.springframework.web.reactive.function.server.RequestPredicates.accept;
import static org.springframework.web.reactive.function.server.RequestPredicates.path;
import static run.halo.app.infra.utils.FileUtils.checkDirectoryTraversal;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.web.WebProperties;
import org.springframework.boot.webflux.autoconfigure.WebFluxRegistrations;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.codec.CodecConfigurer;
import org.springframework.http.codec.HttpMessageWriter;
import org.springframework.http.codec.ServerCodecConfigurer;
import org.springframework.http.codec.json.JacksonJsonDecoder;
import org.springframework.http.codec.json.JacksonJsonEncoder;
import org.springframework.security.authentication.AuthenticationTrustResolver;
import org.springframework.security.authentication.AuthenticationTrustResolverImpl;
import org.springframework.security.core.Authentication;
import org.springframework.web.filter.reactive.ServerWebExchangeContextFilter;
import org.springframework.web.filter.reactive.UrlHandlerFilter;
import org.springframework.web.reactive.config.ResourceHandlerRegistration;
import org.springframework.web.reactive.config.ResourceHandlerRegistry;
import org.springframework.web.reactive.config.WebFluxConfigurer;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import org.springframework.web.reactive.resource.EncodedResourceResolver;
import org.springframework.web.reactive.resource.PathResourceResolver;
import org.springframework.web.reactive.result.method.annotation.RequestMappingHandlerAdapter;
import org.springframework.web.reactive.result.view.ViewResolutionResultHandler;
import org.springframework.web.reactive.result.view.ViewResolver;
import reactor.core.publisher.Mono;
import run.halo.app.core.attachment.AttachmentRootGetter;
import run.halo.app.core.attachment.thumbnail.LocalThumbnailService;
import run.halo.app.core.attachment.thumbnail.ThumbnailResourceTransformer;
import run.halo.app.core.endpoint.WebSocketHandlerMapping;
import run.halo.app.core.endpoint.console.CustomEndpointsBuilder;
import run.halo.app.core.extension.endpoint.CustomEndpoint;
import run.halo.app.infra.SecureRequestMappingHandlerAdapter;
import run.halo.app.infra.properties.AttachmentProperties;
import run.halo.app.infra.properties.HaloProperties;
import run.halo.app.infra.ui.UIThemeService;
import run.halo.app.infra.ui.WebSocketRequestPredicate;
import run.halo.app.infra.webfilter.AdditionalWebFilterChainProxy;
import run.halo.app.plugin.extensionpoint.ExtensionGetter;
import tools.jackson.databind.json.JsonMapper;

@Slf4j
@Configuration
@RequiredArgsConstructor
public class WebFluxConfig implements WebFluxConfigurer {

    private final JsonMapper jsonMapper;

    private final HaloProperties haloProp;

    private final WebProperties webProperties;

    private final ApplicationContext applicationContext;

    private final LocalThumbnailService localThumbnailService;

    private final AttachmentRootGetter attachmentRootGetter;

    private final ObjectProvider<UIThemeService> uiThemeServiceProvider;

    private final AuthenticationTrustResolver authenticationTrustResolver = new AuthenticationTrustResolverImpl();

    @Bean
    WebFluxRegistrations webFluxRegistrations() {
        return new WebFluxRegistrations() {
            @Override
            public RequestMappingHandlerAdapter getRequestMappingHandlerAdapter() {
                // Because we have no chance to customize ServerWebExchangeMethodArgumentResolver,
                // we have to use SecureRequestMappingHandlerAdapter to replace a secure
                // ServerWebExchange.
                return new SecureRequestMappingHandlerAdapter();
            }
        };
    }

    @Bean
    ServerResponse.Context context(CodecConfigurer codec, ViewResolutionResultHandler resultHandler) {
        return new ServerResponse.Context() {
            @Override
            public List<HttpMessageWriter<?>> messageWriters() {
                return codec.getWriters();
            }

            @Override
            public List<ViewResolver> viewResolvers() {
                return resultHandler.getViewResolvers();
            }
        };
    }

    @Override
    public void configureHttpMessageCodecs(ServerCodecConfigurer configurer) {
        // we need to customize the Jackson2Json[Decoder][Encoder] here to serialize and
        // deserialize special types, e.g.: Instant, LocalDateTime. So we use ObjectMapper
        // created by outside.
        configurer.defaultCodecs().jacksonJsonDecoder(new JacksonJsonDecoder(jsonMapper));
        configurer.defaultCodecs().jacksonJsonEncoder(new JacksonJsonEncoder(jsonMapper));
    }

    @Bean
    RouterFunction<ServerResponse> customEndpoints(ApplicationContext context) {
        var builder = new CustomEndpointsBuilder();
        context.getBeansOfType(CustomEndpoint.class).values().forEach(builder::add);
        return builder.build();
    }

    @Bean
    public WebSocketHandlerMapping webSocketHandlerMapping() {
        WebSocketHandlerMapping handlerMapping = new WebSocketHandlerMapping();
        handlerMapping.setOrder(-2);
        return handlerMapping;
    }

    @Bean
    RouterFunction<ServerResponse> uiPageEndpoints() {
        var consolePagePredicate =
                path("/console/**").and(accept(MediaType.TEXT_HTML)).and(new WebSocketRequestPredicate().negate());

        var ucPagePredicate =
                path("/uc/**").and(accept(MediaType.TEXT_HTML)).and(new WebSocketRequestPredicate().negate());

        var consolePageHtml = readHtml(applicationContext.getResource("classpath:/ui/console.html"));

        var ucPageHtml = readHtml(applicationContext.getResource("classpath:/ui/uc.html"));

        return RouterFunctions.route()
                .GET(consolePagePredicate, request -> renderPage(request, consolePageHtml, "console"))
                .GET(ucPagePredicate, request -> renderPage(request, ucPageHtml, "uc"))
                .build();
    }

    private String readHtml(Resource resource) {
        if (!resource.exists()) {
            log.warn("UI page resource does not exist: {}", resource);
            return "";
        }
        try {
            return resource.getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Failed to read UI page: " + resource, e);
        }
    }

    private Mono<ServerResponse> renderPage(ServerRequest request, String template, String surface) {
        var uiThemeService = uiThemeServiceProvider.getObject();
        var username = request.principal()
                .filter(Authentication.class::isInstance)
                .map(Authentication.class::cast)
                .filter(authenticationTrustResolver::isAuthenticated)
                .map(Principal::getName);
        return username.flatMap(name -> uiThemeService.getBootstrap(surface, name))
                .switchIfEmpty(Mono.defer(() -> uiThemeService.getBootstrap(surface, null)))
                .onErrorResume(error -> {
                    log.warn("Failed to resolve UI theme for {}, falling back to defaults.", surface, error);
                    return Mono.just(uiThemeService.emptyBootstrap(surface));
                })
                .map(bootstrap -> uiThemeService.renderIndexHtml(template, bootstrap))
                .flatMap(html -> ServerResponse.ok()
                        .contentType(MediaType.TEXT_HTML)
                        .cacheControl(CacheControl.noStore())
                        .bodyValue(html));
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        var attachmentsRoot = attachmentRootGetter.get();
        var resourceProperties = webProperties.getResources();
        var cacheControl = resourceProperties.getCache().getCachecontrol().toHttpCacheControl();
        if (cacheControl == null) {
            cacheControl = CacheControl.empty();
        }
        final var useLastModified = resourceProperties.getCache().isUseLastModified();

        // Mandatory resource mapping
        var uploadRegistration = registry.addResourceHandler("/upload/**")
                .addResourceLocations(FILE_URL_PREFIX + attachmentsRoot.resolve("upload") + "/")
                .setUseLastModified(useLastModified)
                .setCacheControl(cacheControl);

        registry.addResourceHandler("/ui-assets/**")
                .addResourceLocations("classpath:/ui/ui-assets/")
                .setCacheControl(cacheControl)
                .setUseLastModified(useLastModified)
                .resourceChain(true)
                .addResolver(new EncodedResourceResolver())
                .addResolver(new PathResourceResolver());

        // Additional resource mappings
        var staticResources = haloProp.getAttachment().getResourceMappings();
        for (AttachmentProperties.ResourceMapping staticResource : staticResources) {
            ResourceHandlerRegistration registration;
            if (Objects.equals(staticResource.getPathPattern(), "/upload/**")) {
                registration = uploadRegistration;
            } else {
                registration = registry.addResourceHandler(staticResource.getPathPattern())
                        .setCacheControl(cacheControl)
                        .setUseLastModified(useLastModified);
            }
            for (String location : staticResource.getLocations()) {
                var path = attachmentsRoot.resolve(location);
                checkDirectoryTraversal(attachmentsRoot, path);
                registration.addResourceLocations(FILE_URL_PREFIX + path + "/");
            }
            if (registration != uploadRegistration) {
                applyThumbnailChain(registration);
            }
        }
        applyThumbnailChain(uploadRegistration);

        var haloStaticPath = haloProp.getWorkDir().resolve("static");
        registry.addResourceHandler("/**")
                .addResourceLocations(FILE_URL_PREFIX + haloStaticPath + "/")
                .addResourceLocations(resourceProperties.getStaticLocations())
                .setCacheControl(cacheControl)
                .setUseLastModified(useLastModified)
                .resourceChain(true)
                .addResolver(new EncodedResourceResolver())
                .addResolver(new PathResourceResolver());
    }

    private void applyThumbnailChain(ResourceHandlerRegistration registration) {
        registration.resourceChain(false).addTransformer(new ThumbnailResourceTransformer(localThumbnailService));
    }

    /**
     * Create a WebFilterChainProxy for all AdditionalWebFilters.
     *
     * <p>The reason why the order is -101 is that the current AdditionalWebFilterChainProxy should be executed before
     * WebFilterChainProxy and the order of WebFilterChainProxy is -100.
     *
     * <p>See {@code org.springframework.security.config.annotation.web.reactive
     * .WebFluxSecurityConfiguration#WEB_FILTER_CHAIN_FILTER_ORDER} for more
     *
     * @param extensionGetter extension getter.
     * @return additional web filter chain proxy.
     */
    @Bean
    @Order(-101)
    AdditionalWebFilterChainProxy additionalWebFilterChainProxy(ExtensionGetter extensionGetter) {
        return new AdditionalWebFilterChainProxy(extensionGetter);
    }

    @Bean
    // We expect this filter to be executed before AdditionalWebFilterChainProxy
    @Order(-102)
    ServerWebExchangeContextFilter serverWebExchangeContextFilter() {
        return new ServerWebExchangeContextFilter();
    }

    @Bean
    @Order(Ordered.HIGHEST_PRECEDENCE)
    UrlHandlerFilter urlHandlerFilter() {
        return UrlHandlerFilter.trailingSlashHandler("/**").mutateRequest().build();
    }
}
