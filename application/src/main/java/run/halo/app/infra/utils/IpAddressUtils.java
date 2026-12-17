package run.halo.app.infra.utils;

import lombok.extern.slf4j.Slf4j;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.web.reactive.function.server.ServerRequest;

/**
 * Utility for obtaining the client IP address from an incoming reactive HTTP request.
 *
 * <p>Forwarded headers are validated and applied at the Reactor Netty layer according to
 * {@code halo.proxy.trusted-proxies}, so this utility only reads {@link ServerHttpRequest#getRemoteAddress()} rather
 * than trusting raw client-supplied IP headers.
 */
@Slf4j
public final class IpAddressUtils {

    public static final String UNKNOWN = "unknown";

    private IpAddressUtils() {}

    /**
     * Gets the client IP address from the request's resolved remote address.
     *
     * @param request server HTTP request
     * @return normalized IP address if available, otherwise {@link #UNKNOWN}.
     */
    public static String getClientIp(ServerHttpRequest request) {
        var remoteAddress = request.getRemoteAddress();
        if (remoteAddress == null) {
            return UNKNOWN;
        }
        var address = remoteAddress.getAddress();
        if (address != null) {
            return TrustedProxyMatcher.normalize(address).getHostAddress();
        }
        var parsed = TrustedProxyMatcher.parseIpAddress(remoteAddress.getHostString());
        return parsed != null ? parsed.getHostAddress() : UNKNOWN;
    }

    /**
     * Gets the client IP address from the server request.
     *
     * @param request server request
     * @return normalized IP address if available, otherwise {@link #UNKNOWN}.
     */
    public static String getIpAddress(ServerRequest request) {
        try {
            return getClientIp(request.exchange().getRequest());
        } catch (Exception e) {
            log.warn("Failed to obtain client IP, and fallback to unknown.", e);
            return UNKNOWN;
        }
    }
}
