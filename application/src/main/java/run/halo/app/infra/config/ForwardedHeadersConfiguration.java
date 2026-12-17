package run.halo.app.infra.config;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.reactor.netty.NettyServerCustomizer;
import org.springframework.boot.web.server.autoconfigure.ServerProperties;
import org.springframework.boot.web.server.autoconfigure.ServerProperties.ForwardHeadersStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import reactor.netty.http.server.HttpServer;
import run.halo.app.infra.properties.HaloProperties;
import run.halo.app.infra.utils.TrustedProxyMatcher;

/**
 * Configures Reactor Netty forwarded-header processing using Halo's trusted proxy configuration when
 * {@code server.forward-headers-strategy} is set to {@code native}.
 */
@Configuration(proxyBeanMethods = false)
@ConditionalOnClass({HttpServer.class, NettyServerCustomizer.class})
public class ForwardedHeadersConfiguration {

    @Bean
    NettyServerCustomizer trustedProxyNettyServerCustomizer(
            HaloProperties haloProperties, ObjectProvider<ServerProperties> serverPropertiesProvider) {
        var serverProperties = serverPropertiesProvider.getIfAvailable();
        if (serverProperties == null || serverProperties.getForwardHeadersStrategy() != ForwardHeadersStrategy.NATIVE) {
            return httpServer -> httpServer;
        }
        var proxyProperties = haloProperties.getProxy();
        var matcher = new TrustedProxyMatcher(proxyProperties.getTrustedProxies());
        if (matcher.isEmpty()) {
            return HttpServer::noForwarded;
        }
        var handler = new TrustedProxyForwardedHeaderHandler(matcher, proxyProperties.getClientIpHeader());
        return httpServer -> httpServer.forwarded(handler);
    }
}
