package run.halo.app.infra.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.reactor.netty.NettyServerCustomizer;
import org.springframework.boot.web.server.ForwardedRequestHeaders;
import org.springframework.boot.web.server.autoconfigure.ForwardedHeaderStrategy;
import org.springframework.boot.web.server.autoconfigure.ServerProperties;
import org.springframework.boot.web.server.autoconfigure.ServerPropertyAdapters;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.web.server.adapter.ForwardedHeaderTransformer;
import reactor.netty.http.server.HttpServer;
import run.halo.app.infra.properties.HaloProperties;
import run.halo.app.infra.utils.TrustedProxyMatcher;

/**
 * Configures Reactor Netty forwarded-header processing using Halo's trusted proxy configuration when
 * {@code server.request.header.forwarded.strategy} (or the deprecated {@code server.forward-headers-strategy}) is set
 * to {@code web-server}, {@code native}, or {@code framework}.
 */
@Slf4j
@Configuration(proxyBeanMethods = false)
@ConditionalOnClass({HttpServer.class, NettyServerCustomizer.class})
public class ForwardedHeadersConfiguration {

    @Bean
    NettyServerCustomizer trustedProxyNettyServerCustomizer(
            HaloProperties haloProperties,
            ObjectProvider<ServerProperties> serverPropertiesProvider,
            Environment environment) {
        var serverProperties = serverPropertiesProvider.getIfAvailable();
        if (serverProperties == null) {
            return HttpServer::noForwarded;
        }
        var forwardedHeaders = ServerPropertyAdapters.webServerForwardedRequestHeaders(environment)
                .adapt(serverProperties);
        var frameworkStrategy = forwardedHeaders == null && isFrameworkStrategy(serverProperties);
        if (forwardedHeaders == null && !frameworkStrategy) {
            return HttpServer::noForwarded;
        }
        var proxyProperties = haloProperties.getProxy();
        var matcher = new TrustedProxyMatcher(proxyProperties.getTrustedProxies());
        if (matcher.isEmpty()) {
            return HttpServer::noForwarded;
        }
        var forwardedProperties = serverProperties.getRequest().getHeader().getForwarded();
        if (forwardedProperties.getNaming() != ForwardedRequestHeaders.Naming.X_FORWARDED
                || forwardedProperties.isUsePrefix()) {
            log.warn(
                    "Halo only supports standard X-Forwarded-* headers without prefix; "
                            + "disabling forwarded header processing because naming={} and use-prefix={}.",
                    forwardedProperties.getNaming(),
                    forwardedProperties.isUsePrefix());
            return HttpServer::noForwarded;
        }
        var handler = new TrustedProxyForwardedHeaderHandler(matcher, proxyProperties.getClientIpHeader());
        return httpServer -> httpServer.forwarded(handler);
    }

    @Bean
    ForwardedHeaderTransformer haloForwardedHeaderTransformer(
            ObjectProvider<ServerProperties> serverPropertiesProvider) {
        var serverProperties = serverPropertiesProvider.getIfAvailable();
        if (serverProperties != null && isFrameworkStrategy(serverProperties)) {
            var transformer = new ForwardedHeaderTransformer(false);
            transformer.setRemoveOnly(true);
            return transformer;
        }
        return new NoOpForwardedHeaderTransformer();
    }

    @SuppressWarnings("removal")
    private static boolean isFrameworkStrategy(ServerProperties serverProperties) {
        var strategy = serverProperties.getRequest().getHeader().getForwarded().getStrategy();
        if (strategy != null) {
            return strategy == ForwardedHeaderStrategy.FRAMEWORK;
        }
        return serverProperties.getForwardHeadersStrategy() == ServerProperties.ForwardHeadersStrategy.FRAMEWORK;
    }

    private static final class NoOpForwardedHeaderTransformer extends ForwardedHeaderTransformer {

        private NoOpForwardedHeaderTransformer() {
            super(false);
        }

        @Override
        public ServerHttpRequest apply(ServerHttpRequest request) {
            return request;
        }
    }
}
