package run.halo.app.infra.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;

class HttpSecurityUtilsTest {

    @ParameterizedTest
    @CsvSource({
        "127.0.0.1, true",
        "0.0.0.1, true",
        "100.64.0.1, true",
        "169.254.10.20, true",
        "192.168.1.10, true",
        "198.18.0.1, true",
        "224.0.0.1, true",
        "240.0.0.1, true",
        "255.255.255.255, true",
        "::1, true",
        "fc00::1, true",
        "93.184.216.34, false",
        "8.8.8.8, false",
        "2001:4860:4860::8888, false"
    })
    void isBlockedTest(String host, boolean isBlocked) throws Exception {
        assertEquals(isBlocked, HttpSecurityUtils.isBlocked(InetAddress.getByName(host)));
    }

    @ParameterizedTest
    @MethodSource("embeddedIpv4TestCases")
    void isBlockedForEmbeddedIpv4Test(Inet6Address address, boolean isBlocked) {
        assertEquals(isBlocked, HttpSecurityUtils.isBlocked(address));
    }

    static Stream<Arguments> embeddedIpv4TestCases() {
        return Stream.of(
                // IPv4-mapped IPv6: ::ffff:0:0/96
                Arguments.of(ipv4Mapped(127, 0, 0, 1), true),
                Arguments.of(ipv4Mapped(10, 0, 0, 1), true),
                Arguments.of(ipv4Mapped(192, 168, 0, 1), true),
                Arguments.of(ipv4Mapped(169, 254, 169, 254), true),
                Arguments.of(ipv4Mapped(100, 64, 0, 1), true),
                Arguments.of(ipv4Mapped(198, 18, 0, 1), true),
                Arguments.of(ipv4Mapped(240, 0, 0, 1), true),
                Arguments.of(ipv4Mapped(8, 8, 8, 8), false),
                // IPv4-compatible IPv6: ::/96
                Arguments.of(ipv4Compatible(127, 0, 0, 1), true),
                Arguments.of(ipv4Compatible(10, 0, 0, 1), true),
                Arguments.of(ipv4Compatible(192, 168, 0, 1), true),
                Arguments.of(ipv4Compatible(169, 254, 169, 254), true),
                Arguments.of(ipv4Compatible(8, 8, 8, 8), false),
                // NAT64 well-known prefix: 64:ff9b::/96
                Arguments.of(nat64(127, 0, 0, 1), true),
                Arguments.of(nat64(10, 0, 0, 1), true),
                Arguments.of(nat64(192, 168, 0, 1), true),
                Arguments.of(nat64(169, 254, 169, 254), true),
                Arguments.of(nat64(8, 8, 8, 8), false),
                // 6to4: 2002::/16
                Arguments.of(sixToFour(127, 0, 0, 1), true),
                Arguments.of(sixToFour(10, 0, 0, 1), true),
                Arguments.of(sixToFour(192, 168, 0, 1), true),
                Arguments.of(sixToFour(169, 254, 169, 254), true),
                Arguments.of(sixToFour(8, 8, 8, 8), false),
                // Public IPv6 addresses ending with private IPv4 bytes must not be misclassified.
                Arguments.of(inet6(0x20, 0x01, 0x48, 0x60, 0x48, 0x60, 0, 0, 0, 0, 0, 0, 127, 0, 0, 1), false),
                Arguments.of(inet6(0x26, 0x06, 0x47, 0x00, 0x47, 0x00, 0, 0, 0, 0, 0, 0, 169, 254, 169, 254), false));
    }

    private static Inet6Address ipv4Mapped(int first, int second, int third, int fourth) {
        return inet6(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0xff, 0xff, first, second, third, fourth);
    }

    private static Inet6Address ipv4Compatible(int first, int second, int third, int fourth) {
        return inet6(0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, first, second, third, fourth);
    }

    private static Inet6Address nat64(int first, int second, int third, int fourth) {
        return inet6(0x00, 0x64, 0xff, 0x9b, 0, 0, 0, 0, 0, 0, 0, 0, first, second, third, fourth);
    }

    private static Inet6Address sixToFour(int first, int second, int third, int fourth) {
        return inet6(0x20, 0x02, first, second, third, fourth);
    }

    private static Inet6Address inet6(int... octets) {
        byte[] bytes = new byte[16];
        for (int i = 0; i < octets.length; i++) {
            bytes[i] = (byte) octets[i];
        }
        try {
            return Inet6Address.getByAddress(null, bytes, -1);
        } catch (UnknownHostException e) {
            throw new IllegalStateException(e);
        }
    }
}
