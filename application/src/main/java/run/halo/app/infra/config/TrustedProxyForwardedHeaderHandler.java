package run.halo.app.infra.config;

import io.netty.handler.codec.http.HttpHeaders;
import io.netty.handler.codec.http.HttpRequest;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiFunction;
import java.util.regex.Pattern;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.util.StringUtils;
import reactor.netty.http.server.ConnectionInfo;
import reactor.netty.transport.AddressUtils;
import run.halo.app.infra.utils.TrustedProxyMatcher;

/**
 * Reactor Netty forwarded header handler that only honors forwarding headers when the direct TCP peer matches
 * {@link TrustedProxyMatcher}, and resolves {@code X-Forwarded-For} from right to left to prevent client-side header
 * spoofing.
 */
@Slf4j
public final class TrustedProxyForwardedHeaderHandler
        implements BiFunction<ConnectionInfo, HttpRequest, ConnectionInfo> {

    static final String X_FORWARDED_FOR = "X-Forwarded-For";
    static final String X_REAL_IP = "X-Real-IP";
    static final String X_FORWARDED_PROTO = "X-Forwarded-Proto";
    static final String X_FORWARDED_HOST = "X-Forwarded-Host";
    static final String X_FORWARDED_PORT = "X-Forwarded-Port";

    private static final Pattern X_FORWARDED_PROTO_PATTERN = Pattern.compile("^[a-zA-Z][a-zA-Z0-9+.-]*$");

    private final TrustedProxyMatcher trustedProxyMatcher;
    private final @Nullable String clientIpHeader;

    public TrustedProxyForwardedHeaderHandler(
            TrustedProxyMatcher trustedProxyMatcher, @Nullable String clientIpHeader) {
        this.trustedProxyMatcher = trustedProxyMatcher;
        this.clientIpHeader = StringUtils.hasText(clientIpHeader) ? clientIpHeader.trim() : null;
    }

    @Override
    public ConnectionInfo apply(ConnectionInfo connectionInfo, HttpRequest request) {
        var peerSocketAddress = connectionInfo.getRemoteAddress();
        if (peerSocketAddress == null || peerSocketAddress.isUnresolved() || peerSocketAddress.getAddress() == null) {
            return connectionInfo;
        }
        var peerAddress = TrustedProxyMatcher.normalize(peerSocketAddress.getAddress());
        if (!trustedProxyMatcher.isTrusted(peerAddress)) {
            return connectionInfo;
        }

        var headers = request.headers();
        var resolution = resolveClientIp(headers, peerAddress);
        var updated = connectionInfo.withRemoteAddress(new InetSocketAddress(resolution.clientIp(), 0));
        return applyForwardedHostAndScheme(updated, headers, resolution.trustedHopsInHeader());
    }

    ClientIpResolution resolveClientIp(HttpHeaders headers, InetAddress peerAddress) {
        if (clientIpHeader != null) {
            return resolveFromExplicitHeader(headers, clientIpHeader, peerAddress);
        }

        var xffEntries = collectCommaSeparatedValues(headers, X_FORWARDED_FOR);
        if (!xffEntries.isEmpty()) {
            return resolveFromXForwardedFor(xffEntries, peerAddress);
        }

        // Fallback to X-Real-IP only when X-Forwarded-For is absent and the peer is a trusted proxy.
        var realIp = findLastValidIp(collectCommaSeparatedValues(headers, X_REAL_IP));
        return new ClientIpResolution(realIp != null ? realIp : peerAddress, 0);
    }

    private ClientIpResolution resolveFromExplicitHeader(
            HttpHeaders headers, String headerName, InetAddress peerAddress) {
        var values = collectCommaSeparatedValues(headers, headerName);
        var resolved = findLastValidIp(values);
        if (resolved != null) {
            return new ClientIpResolution(resolved, 0);
        }
        if (!values.isEmpty() && log.isDebugEnabled()) {
            log.debug(
                    "Ignoring invalid client IP header '{}' from trusted proxy {}; falling back to peer IP.",
                    headerName,
                    peerAddress.getHostAddress());
        }
        return new ClientIpResolution(peerAddress, 0);
    }

    private ClientIpResolution resolveFromXForwardedFor(List<String> xffEntries, InetAddress peerAddress) {
        InetAddress lastValid = null;
        int trustedHops = 0;
        for (int i = xffEntries.size() - 1; i >= 0; i--) {
            var parsed = TrustedProxyMatcher.parseIpAddress(xffEntries.get(i));
            if (parsed == null) {
                logInvalidXffToken(xffEntries.get(i), peerAddress);
                return new ClientIpResolution(peerAddress, 0);
            }
            lastValid = parsed;
            if (!trustedProxyMatcher.isTrusted(parsed)) {
                return new ClientIpResolution(parsed, trustedHops);
            }
            trustedHops++;
        }
        if (lastValid != null) {
            return new ClientIpResolution(lastValid, Math.max(0, trustedHops - 1));
        }
        return new ClientIpResolution(peerAddress, 0);
    }

    private void logInvalidXffToken(String token, InetAddress peerAddress) {
        if (log.isDebugEnabled()) {
            log.debug(
                    "Stopping X-Forwarded-For traversal at invalid token '{}' from trusted proxy {}.",
                    token,
                    peerAddress.getHostAddress());
        }
    }

    private static @Nullable InetAddress findLastValidIp(List<String> values) {
        for (int i = values.size() - 1; i >= 0; i--) {
            var parsed = TrustedProxyMatcher.parseIpAddress(values.get(i));
            if (parsed != null) {
                return parsed;
            }
        }
        return null;
    }

    private ConnectionInfo applyForwardedHostAndScheme(
            ConnectionInfo connectionInfo, HttpHeaders headers, int trustedHopsInHeader) {
        var proto = extractTrustedValue(headers, X_FORWARDED_PROTO, trustedHopsInHeader);
        if (proto != null && X_FORWARDED_PROTO_PATTERN.matcher(proto).matches()) {
            connectionInfo = connectionInfo.withScheme(proto);
        }

        var host = extractTrustedValue(headers, X_FORWARDED_HOST, trustedHopsInHeader);
        if (host != null) {
            try {
                var hostAddress = AddressUtils.parseAddress(
                        host, ConnectionInfo.getDefaultHostPort(connectionInfo.getScheme()), true);
                connectionInfo = connectionInfo.withHostAddress(hostAddress);
            } catch (IllegalArgumentException ex) {
                log.debug("Ignoring invalid X-Forwarded-Host '{}' from trusted proxy.", host);
            }
        }

        var portValue = extractTrustedValue(headers, X_FORWARDED_PORT, trustedHopsInHeader);
        if (portValue != null) {
            var port = parsePort(portValue);
            if (port == null) {
                log.debug("Ignoring invalid X-Forwarded-Port '{}' from trusted proxy.", portValue);
            } else {
                var hostAddress = AddressUtils.createUnresolved(
                        connectionInfo.getHostAddress().getHostString(), port);
                connectionInfo = connectionInfo.withHostAddress(hostAddress, connectionInfo.getHostName(), port);
            }
        }

        return connectionInfo;
    }

    private static @Nullable String extractTrustedValue(
            HttpHeaders headers, String headerName, int trustedHopsInHeader) {
        var values = collectCommaSeparatedValues(headers, headerName);
        if (values.isEmpty()) {
            return null;
        }
        int index = Math.max(0, values.size() - 1 - trustedHopsInHeader);
        return values.get(index);
    }

    private static List<String> collectCommaSeparatedValues(HttpHeaders headers, String headerName) {
        var rawHeaders = headers.getAll(headerName);
        if (rawHeaders.isEmpty()) {
            return List.of();
        }
        var result = new ArrayList<String>();
        for (var header : rawHeaders) {
            if (header == null) {
                continue;
            }
            int start = 0;
            int length = header.length();
            while (start <= length) {
                int comma = header.indexOf(',', start);
                int end = comma < 0 ? length : comma;
                String token = header.substring(start, end).trim();
                if (!token.isEmpty()) {
                    result.add(token);
                }
                if (comma < 0) {
                    break;
                }
                start = comma + 1;
            }
        }
        return result;
    }

    private static @Nullable Integer parsePort(String portValue) {
        if (portValue.isEmpty() || portValue.length() > 5) {
            return null;
        }
        int port = 0;
        for (int i = 0; i < portValue.length(); i++) {
            char c = portValue.charAt(i);
            if (!Character.isDigit(c)) {
                return null;
            }
            port = port * 10 + (c - '0');
        }
        if (port < 1 || port > 65535) {
            return null;
        }
        return port;
    }

    record ClientIpResolution(InetAddress clientIp, int trustedHopsInHeader) {}
}
