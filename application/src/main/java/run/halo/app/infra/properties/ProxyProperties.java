package run.halo.app.infra.properties;

import java.util.ArrayList;
import java.util.List;
import lombok.Data;

/** Reverse proxy configuration for resolving forwarded headers and client IP addresses. */
@Data
public class ProxyProperties {

    /**
     * Default trusted proxy ranges covering loopback, RFC 1918 private networks, link-local, and IPv6
     * loopback/ULA/link-local addresses (aligned with Rails/Tomcat defaults).
     */
    @SuppressWarnings("java:S1313")
    public static final List<String> DEFAULT_TRUSTED_PROXIES = List.of(
            "127.0.0.0/8",
            "10.0.0.0/8",
            "172.16.0.0/12",
            "192.168.0.0/16",
            "169.254.0.0/16",
            "::1/128",
            "fc00::/7",
            "fe80::/10");

    /**
     * CIDR blocks or single IP addresses of trusted reverse proxies. Forwarded headers are honored only when the direct
     * TCP peer IP matches an entry in this list. Set to an empty list when Halo is exposed directly to the internet
     * without a reverse proxy.
     */
    private List<String> trustedProxies = new ArrayList<>(DEFAULT_TRUSTED_PROXIES);

    /**
     * Optional single HTTP header name containing the real client IP (e.g. {@code CF-Connecting-IP}). Only honored when
     * the direct TCP peer matches {@link #trustedProxies}. When blank, standard {@code X-Forwarded-For} (right-to-left)
     * with {@code X-Real-IP} fallback is used.
     */
    private String clientIpHeader;

    public void setTrustedProxies(List<String> trustedProxies) {
        this.trustedProxies = trustedProxies == null ? new ArrayList<>() : new ArrayList<>(trustedProxies);
    }
}
