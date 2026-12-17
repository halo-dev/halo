package run.halo.app.infra.utils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.common.net.InetAddresses;
import java.net.InetAddress;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import run.halo.app.infra.properties.ProxyProperties;

class TrustedProxyMatcherTest {

    @Test
    void defaultTrustedProxiesMatchLoopbackAndPrivateRanges() {
        var matcher = new TrustedProxyMatcher(ProxyProperties.DEFAULT_TRUSTED_PROXIES);

        assertThat(matcher.isTrusted(InetAddresses.forString("127.0.0.1"))).isTrue();
        assertThat(matcher.isTrusted(InetAddresses.forString("127.255.255.254")))
                .isTrue();
        assertThat(matcher.isTrusted(InetAddresses.forString("10.0.0.1"))).isTrue();
        assertThat(matcher.isTrusted(InetAddresses.forString("172.16.0.1"))).isTrue();
        assertThat(matcher.isTrusted(InetAddresses.forString("172.31.255.254"))).isTrue();
        assertThat(matcher.isTrusted(InetAddresses.forString("192.168.1.10"))).isTrue();
        assertThat(matcher.isTrusted(InetAddresses.forString("169.254.1.1"))).isTrue();
        assertThat(matcher.isTrusted(InetAddresses.forString("::1"))).isTrue();
        assertThat(matcher.isTrusted(InetAddresses.forString("fd12:3456:789a::1")))
                .isTrue();
        assertThat(matcher.isTrusted(InetAddresses.forString("fe80::1"))).isTrue();

        assertThat(matcher.isTrusted(InetAddresses.forString("172.15.255.255"))).isFalse();
        assertThat(matcher.isTrusted(InetAddresses.forString("172.32.0.1"))).isFalse();
        assertThat(matcher.isTrusted(InetAddresses.forString("203.0.113.10"))).isFalse();
        assertThat(matcher.isTrusted(InetAddresses.forString("1.1.1.1"))).isFalse();
        assertThat(matcher.isTrusted(InetAddresses.forString("2001:db8::1"))).isFalse();
    }

    @Test
    void emptyMatcherTrustsNothing() {
        var matcher = new TrustedProxyMatcher(List.of());
        assertThat(matcher.isEmpty()).isTrue();
        assertThat(matcher.isTrusted(InetAddresses.forString("127.0.0.1"))).isFalse();
        assertThat(matcher.isTrusted(null)).isFalse();
    }

    @Test
    void matchesSingleIpAndNonByteAlignedCidr() {
        var matcher = new TrustedProxyMatcher(List.of("203.0.113.5", "198.51.100.128/25", "2001:db8:abcd::/48"));

        assertThat(matcher.isTrusted(InetAddresses.forString("203.0.113.5"))).isTrue();
        assertThat(matcher.isTrusted(InetAddresses.forString("203.0.113.6"))).isFalse();

        assertThat(matcher.isTrusted(InetAddresses.forString("198.51.100.128"))).isTrue();
        assertThat(matcher.isTrusted(InetAddresses.forString("198.51.100.255"))).isTrue();
        assertThat(matcher.isTrusted(InetAddresses.forString("198.51.100.127"))).isFalse();

        assertThat(matcher.isTrusted(InetAddresses.forString("2001:db8:abcd:ffff::1")))
                .isTrue();
        assertThat(matcher.isTrusted(InetAddresses.forString("2001:db8:abce::1")))
                .isFalse();
    }

    @Test
    void matchesZeroPrefixWildcardPerFamily() {
        var ipv4All = new TrustedProxyMatcher(List.of("0.0.0.0/0"));
        assertThat(ipv4All.isTrusted(InetAddresses.forString("203.0.113.1"))).isTrue();
        assertThat(ipv4All.isTrusted(InetAddresses.forString("2001:db8::1"))).isFalse();

        var ipv6All = new TrustedProxyMatcher(List.of("::/0"));
        assertThat(ipv6All.isTrusted(InetAddresses.forString("2001:db8::1"))).isTrue();
        assertThat(ipv6All.isTrusted(InetAddresses.forString("203.0.113.1"))).isFalse();
    }

    @Test
    void normalizesIpv4MappedIpv6Addresses() throws Exception {
        byte[] mappedLoopback = new byte[] {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, (byte) 0xff, (byte) 0xff, 127, 0, 0, 1};
        InetAddress rawMapped = InetAddress.getByAddress(mappedLoopback);
        InetAddress normalized = TrustedProxyMatcher.normalize(rawMapped);

        assertThat(normalized.getHostAddress()).isEqualTo("127.0.0.1");

        var matcher = new TrustedProxyMatcher(List.of("127.0.0.0/8"));
        assertThat(matcher.isTrusted(rawMapped)).isTrue();
    }

    @Test
    void parseIpAddressHandlesValidFormatsAndRejectsInvalidOnes() {
        assertThat(TrustedProxyMatcher.parseIpAddress("203.0.113.10"))
                .isEqualTo(InetAddresses.forString("203.0.113.10"));
        assertThat(TrustedProxyMatcher.parseIpAddress(" 203.0.113.10:54321 "))
                .isEqualTo(InetAddresses.forString("203.0.113.10"));
        assertThat(TrustedProxyMatcher.parseIpAddress("2001:db8::1")).isEqualTo(InetAddresses.forString("2001:db8::1"));
        assertThat(TrustedProxyMatcher.parseIpAddress("[2001:db8::1]:443"))
                .isEqualTo(InetAddresses.forString("2001:db8::1"));
        assertThat(TrustedProxyMatcher.parseIpAddress("[2001:db8::1]"))
                .isEqualTo(InetAddresses.forString("2001:db8::1"));
        assertThat(TrustedProxyMatcher.parseIpAddress("::ffff:203.0.113.10"))
                .isEqualTo(InetAddresses.forString("203.0.113.10"));

        assertThat(TrustedProxyMatcher.parseIpAddress(null)).isNull();
        assertThat(TrustedProxyMatcher.parseIpAddress("")).isNull();
        assertThat(TrustedProxyMatcher.parseIpAddress("unknown")).isNull();
        assertThat(TrustedProxyMatcher.parseIpAddress("UNKNOWN")).isNull();
        assertThat(TrustedProxyMatcher.parseIpAddress("example.com")).isNull();
        assertThat(TrustedProxyMatcher.parseIpAddress("<script>alert(1)</script>"))
                .isNull();
        assertThat(TrustedProxyMatcher.parseIpAddress("fe80::1%eth0")).isNull();
        assertThat(TrustedProxyMatcher.parseIpAddress("203.0.113.10:99999")).isNull();
        assertThat(TrustedProxyMatcher.parseIpAddress("203.0.113.10:0")).isNull();
        assertThat(TrustedProxyMatcher.parseIpAddress("[2001:db8::1]:abc")).isNull();
        assertThat(TrustedProxyMatcher.parseIpAddress("0177.0.0.1")).isNull();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {"", " ", "not-an-ip", "192.168.1.0/33", "192.168.1.0/-1", "2001:db8::/129", "10.0.0.1/8/16"})
    void rejectsInvalidCidrEntries(String invalidEntry) {
        assertThat(TrustedProxyMatcher.isValidCidr(invalidEntry)).isFalse();
        if (!invalidEntry.isBlank()) {
            assertThatThrownBy(() -> new TrustedProxyMatcher(List.of(invalidEntry)))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }
}
