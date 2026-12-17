package run.halo.app.infra.utils;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.common.net.InetAddresses;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;

class IpAddressUtilsTest {

    @Test
    void ignoresRawForwardedHeadersAndUsesRemoteAddress() {
        var headers = new HttpHeaders();
        headers.add("X-Forwarded-For", "1.1.1.1, 2.2.2.2");
        headers.add("X-Real-IP", "3.3.3.3");
        headers.add("CF-Connecting-IP", "4.4.4.4");
        headers.add("Proxy-Client-IP", "5.5.5.5");
        var request = MockServerHttpRequest.get("/")
                .headers(headers)
                .remoteAddress(new InetSocketAddress(InetAddresses.forString("203.0.113.10"), 12345))
                .build();

        assertEquals("203.0.113.10", IpAddressUtils.getClientIp(request));
    }

    @Test
    void returnsUnknownWhenRemoteAddressIsNullEvenIfHeadersPresent() {
        var request = MockServerHttpRequest.get("/")
                .header("X-Forwarded-For", "203.0.113.10")
                .header("X-Real-IP", "203.0.113.11")
                .header("CF-Connecting-IP", "203.0.113.12")
                .build();

        assertEquals(IpAddressUtils.UNKNOWN, IpAddressUtils.getClientIp(request));
    }

    @Test
    void returnsUnknownWhenRemoteAddressIsUnresolvedHostname() {
        var request = MockServerHttpRequest.get("/")
                .remoteAddress(InetSocketAddress.createUnresolved("localhost", 8090))
                .build();

        assertEquals(IpAddressUtils.UNKNOWN, IpAddressUtils.getClientIp(request));
    }

    @Test
    void parsesUnresolvedNumericIpRemoteAddress() {
        var request = MockServerHttpRequest.get("/")
                .remoteAddress(InetSocketAddress.createUnresolved("203.0.113.20", 0))
                .build();

        assertEquals("203.0.113.20", IpAddressUtils.getClientIp(request));
    }

    @Test
    void normalizesIpv4MappedIpv6RemoteAddress() throws Exception {
        byte[] mapped = new byte[] {0, 0, 0, 0, 0, 0, 0, 0, 0, 0, (byte) 0xff, (byte) 0xff, 127, 0, 0, 1};
        var request = MockServerHttpRequest.get("/")
                .remoteAddress(new InetSocketAddress(InetAddress.getByAddress(mapped), 8090))
                .build();

        assertEquals("127.0.0.1", IpAddressUtils.getClientIp(request));
    }
}
