package run.halo.app.infra.utils;

import com.google.common.net.InetAddresses;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.util.StringUtils;

/**
 * Matches IP addresses against a configured list of trusted proxy IPs and CIDR blocks without performing any DNS
 * lookups.
 */
public final class TrustedProxyMatcher {

    private final List<CidrBlock> trustedBlocks;

    public TrustedProxyMatcher(Collection<String> trustedProxies) {
        var blocks = new ArrayList<CidrBlock>();
        if (trustedProxies != null) {
            for (var entry : trustedProxies) {
                if (StringUtils.hasText(entry)) {
                    blocks.add(parseCidr(entry));
                }
            }
        }
        this.trustedBlocks = List.copyOf(blocks);
    }

    public boolean isEmpty() {
        return trustedBlocks.isEmpty();
    }

    public boolean isTrusted(@Nullable InetAddress address) {
        if (address == null || trustedBlocks.isEmpty()) {
            return false;
        }
        var normalized = normalize(address);
        var targetBytes = normalized.getAddress();
        for (var block : trustedBlocks) {
            if (block.matches(targetBytes)) {
                return true;
            }
        }
        return false;
    }

    /** Checks whether the given string is a valid single IP address or CIDR block. */
    public static boolean isValidCidr(@Nullable String entry) {
        if (!StringUtils.hasText(entry)) {
            return false;
        }
        try {
            parseCidr(entry);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /**
     * Parses a raw IP token from an HTTP header (optionally bracketed IPv6 or {@code ip:port}) into a normalized
     * {@link InetAddress} without triggering DNS resolution.
     *
     * @return the normalized {@link InetAddress}, or {@code null} if invalid.
     */
    @Nullable
    public static InetAddress parseIpAddress(@Nullable String raw) {
        if (!StringUtils.hasText(raw)) {
            return null;
        }
        var trimmed = raw.trim();
        if (IpAddressUtils.UNKNOWN.equalsIgnoreCase(trimmed)) {
            return null;
        }
        // Reject scope/zone identifiers from untrusted headers.
        if (trimmed.indexOf('%') >= 0) {
            return null;
        }

        String candidate = stripBracketsAndPort(trimmed);
        if (candidate == null || !InetAddresses.isInetAddress(candidate)) {
            return null;
        }
        return normalize(InetAddresses.forString(candidate));
    }

    private static @Nullable String stripBracketsAndPort(String value) {
        if (value.startsWith("[")) {
            return stripBracketedIpv6(value);
        }
        return stripIpv4Port(value);
    }

    private static @Nullable String stripBracketedIpv6(String value) {
        int closingBracket = value.indexOf(']');
        if (closingBracket <= 1) {
            return null;
        }
        String afterBracket = value.substring(closingBracket + 1);
        if (!afterBracket.isEmpty() && (!afterBracket.startsWith(":") || !isValidPort(afterBracket.substring(1)))) {
            return null;
        }
        return value.substring(1, closingBracket);
    }

    private static @Nullable String stripIpv4Port(String value) {
        int firstColon = value.indexOf(':');
        if (firstColon <= 0 || value.indexOf(':', firstColon + 1) >= 0) {
            return value;
        }
        String portPart = value.substring(firstColon + 1);
        return isValidPort(portPart) ? value.substring(0, firstColon) : null;
    }

    /**
     * Normalizes an IPv4-mapped IPv6 address (e.g. {@code ::ffff:127.0.0.1}) into its IPv4 equivalent so matching and
     * formatting are consistent across dual-stack JVMs.
     */
    public static InetAddress normalize(InetAddress address) {
        if (address instanceof Inet6Address) {
            byte[] bytes = address.getAddress();
            if (bytes.length == 16 && isIpv4Mapped(bytes)) {
                byte[] ipv4 = new byte[4];
                System.arraycopy(bytes, 12, ipv4, 0, 4);
                try {
                    return InetAddress.getByAddress(ipv4);
                } catch (UnknownHostException e) {
                    // Unreachable for 4-byte array
                    throw new IllegalStateException(e);
                }
            }
        }
        return address;
    }

    private static boolean isIpv4Mapped(byte[] bytes) {
        for (int i = 0; i < 10; i++) {
            if (bytes[i] != 0) {
                return false;
            }
        }
        return bytes[10] == (byte) 0xff && bytes[11] == (byte) 0xff;
    }

    private static boolean isValidPort(String portText) {
        if (portText.isEmpty() || portText.length() > 5) {
            return false;
        }
        int port = 0;
        for (int i = 0; i < portText.length(); i++) {
            char c = portText.charAt(i);
            if (c < '0' || c > '9') {
                return false;
            }
            port = port * 10 + (c - '0');
        }
        return port >= 1 && port <= 65535;
    }

    private static CidrBlock parseCidr(String entry) {
        String trimmed = entry.trim();
        int slashIndex = trimmed.indexOf('/');
        String ipPart;
        int prefixLength;
        if (slashIndex < 0) {
            ipPart = trimmed;
            if (!InetAddresses.isInetAddress(ipPart)) {
                throw new IllegalArgumentException("Invalid IP address in trustedProxies: " + entry);
            }
            InetAddress address = normalize(InetAddresses.forString(ipPart));
            prefixLength = address.getAddress().length * 8;
            return new CidrBlock(address.getAddress(), prefixLength);
        }

        if (trimmed.indexOf('/', slashIndex + 1) >= 0) {
            throw new IllegalArgumentException("Invalid CIDR entry in trustedProxies: " + entry);
        }
        ipPart = trimmed.substring(0, slashIndex).trim();
        String prefixPart = trimmed.substring(slashIndex + 1).trim();
        if (!InetAddresses.isInetAddress(ipPart) || prefixPart.isEmpty()) {
            throw new IllegalArgumentException("Invalid CIDR entry in trustedProxies: " + entry);
        }
        InetAddress address = normalize(InetAddresses.forString(ipPart));
        int maxBits = address.getAddress().length * 8;
        try {
            prefixLength = Integer.parseInt(prefixPart);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid CIDR prefix length in trustedProxies: " + entry, e);
        }
        if (prefixLength < 0 || prefixLength > maxBits) {
            throw new IllegalArgumentException("CIDR prefix length out of range in trustedProxies: " + entry);
        }
        return new CidrBlock(address.getAddress(), prefixLength);
    }

    private static final class CidrBlock {

        private final byte[] networkBytes;
        private final int prefixLength;

        private CidrBlock(byte[] networkBytes, int prefixLength) {
            this.networkBytes = networkBytes;
            this.prefixLength = prefixLength;
        }

        boolean matches(byte[] targetBytes) {
            if (targetBytes.length != networkBytes.length) {
                return false;
            }
            if (prefixLength == 0) {
                return true;
            }
            int fullBytes = prefixLength / 8;
            int remainingBits = prefixLength % 8;
            for (int i = 0; i < fullBytes; i++) {
                if (targetBytes[i] != networkBytes[i]) {
                    return false;
                }
            }
            if (remainingBits > 0) {
                int mask = (0xFF << (8 - remainingBits)) & 0xFF;
                return (targetBytes[fullBytes] & mask) == (networkBytes[fullBytes] & mask);
            }
            return true;
        }
    }
}
