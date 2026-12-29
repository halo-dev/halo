package run.halo.app.infra.utils;

import io.netty.channel.ChannelOption;
import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.UnknownHostException;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicLong;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.core.io.buffer.DataBufferLimitException;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.web.reactive.function.client.ExchangeFilterFunction;
import reactor.netty.http.client.HttpClient;

@Slf4j
public enum HttpSecurityUtils {
    ;

    /**
     * Create a secure HttpClient that blocks connections to private, local, and special-use IP addresses to prevent
     * SSRF attacks.
     *
     * @return a configured HttpClient instance with security measures in place
     */
    public static HttpClient secureHttpClient() {
        return HttpClient.create()
                .followRedirect(false)
                .responseTimeout(Duration.ofSeconds(10))
                .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, 5000)
                .resolvedAddressesSelector((config, resolvedAddresses) -> resolvedAddresses.stream()
                        .filter(address -> address instanceof InetSocketAddress)
                        .map(address -> (InetSocketAddress) address)
                        .filter(inetSocketAddress -> !isBlocked(inetSocketAddress.getAddress()))
                        .toList());
    }

    public static ExchangeFilterFunction maxResponseSizeFilter(long maxByteCount) {
        return (request, next) -> next.exchange(request)
                .map(response -> response.mutate()
                        .body(body -> {
                            var countDown = new AtomicLong(maxByteCount);
                            return body.handle((buffer, sink) -> {
                                long remainder = countDown.addAndGet(-buffer.readableByteCount());
                                if (remainder < 0) {
                                    DataBufferUtils.release(buffer);
                                    sink.error(new DataBufferLimitException(
                                            "Response body exceeds the maximum allowed size of " + maxByteCount
                                                    + " bytes"));
                                } else {
                                    sink.next(buffer);
                                }
                            });
                        })
                        .build());
    }

    static boolean isBlocked(InetAddress address) {
        if (address.isAnyLocalAddress()
                || address.isLoopbackAddress()
                || address.isLinkLocalAddress()
                || address.isSiteLocalAddress()
                || address.isMulticastAddress()
                || isSpecialUseIpv4(address)
                || isUniqueLocalIpv6(address)) {
            return true;
        }
        if (address instanceof Inet6Address inet6Address) {
            var embeddedIpv4 = extractEmbeddedIpv4(inet6Address);
            return embeddedIpv4 != null && isBlocked(embeddedIpv4);
        }
        return false;
    }

    private static @Nullable Inet4Address extractEmbeddedIpv4(Inet6Address address) {
        byte[] bytes = address.getAddress();
        // IPv4-mapped IPv6 address: ::ffff:0:0/96
        if (isZero(bytes, 0, 10) && bytes[10] == (byte) 0xff && bytes[11] == (byte) 0xff) {
            return toIpv4Address(bytes, 12);
        }
        // IPv4-compatible IPv6 address: ::/96
        if (isZero(bytes, 0, 12)) {
            return toIpv4Address(bytes, 12);
        }
        // NAT64 well-known prefix: 64:ff9b::/96
        if (bytes[0] == 0x00
                && bytes[1] == 0x64
                && bytes[2] == (byte) 0xff
                && bytes[3] == (byte) 0x9b
                && isZero(bytes, 4, 8)) {
            return toIpv4Address(bytes, 12);
        }
        // 6to4 address: 2002::/16, with the IPv4 address in bits 16-47
        if (bytes[0] == 0x20 && bytes[1] == 0x02) {
            return toIpv4Address(bytes, 2);
        }
        return null;
    }

    private static Inet4Address toIpv4Address(byte[] bytes, int offset) {
        byte[] ipv4 = new byte[4];
        System.arraycopy(bytes, offset, ipv4, 0, ipv4.length);
        try {
            return (Inet4Address) InetAddress.getByAddress(ipv4);
        } catch (UnknownHostException e) {
            // Unreachable for 4-byte array
            throw new IllegalStateException(e);
        }
    }

    private static boolean isZero(byte[] bytes, int offset, int length) {
        for (int i = offset; i < offset + length; i++) {
            if (bytes[i] != 0) {
                return false;
            }
        }
        return true;
    }

    static boolean isSpecialUseIpv4(InetAddress address) {
        if (!(address instanceof Inet4Address inet4Address)) {
            return false;
        }
        byte[] bytes = inet4Address.getAddress();
        int first = Byte.toUnsignedInt(bytes[0]);
        int second = Byte.toUnsignedInt(bytes[1]);

        // Used for "self-identification" during boot-up or to represent the default route.
        return first == 0
                // Shared Address Space for Carrier-Grade NAT (CGN), often used by ISPs to share one
                // public IP among many subscribers.
                || (first == 100 && second >= 64 && second <= 127)
                // Benchmarking and performance testing between subnets.
                || (first == 198 && (second == 18 || second == 19))
                // Reserved (formerly Class E) for future or experimental use and should not be used
                // in typical configurations.
                || first >= 240;
    }

    static boolean isUniqueLocalIpv6(InetAddress address) {
        if (!(address instanceof Inet6Address inet6Address)) {
            return false;
        }
        return (inet6Address.getAddress()[0] & 0xfe) == 0xfc;
    }
}
