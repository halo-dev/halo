package run.halo.app.infra.properties;

import java.net.MalformedURLException;
import java.net.URL;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.SimpleErrors;

class HaloPropertiesTest {

    static Stream<Arguments> validateTest() throws MalformedURLException {
        return Stream.of(
                Arguments.of(true, new URL("http://localhost:8080"), true),
                Arguments.of(false, new URL("http://localhost:8080"), true),
                Arguments.of(true, new URL("https://localhost:8080"), true),
                Arguments.of(false, new URL("https://localhost:8080"), true),
                Arguments.of(true, new URL("ftp://localhost:8080"), false),
                Arguments.of(false, new URL("ftp://localhost:8080"), false),
                Arguments.of(true, new URL("http:www/halo/run"), false),
                Arguments.of(false, new URL("http:www/halo.run"), false),
                Arguments.of(true, new URL("https:www/halo/run"), false),
                Arguments.of(false, new URL("https:www/halo/run"), false),
                Arguments.of(true, new URL("https:///path"), false),
                Arguments.of(false, new URL("https:///path"), false),
                Arguments.of(true, new URL("http:///path"), false),
                Arguments.of(false, new URL("http:///path"), false),
                Arguments.of(true, null, false),
                Arguments.of(false, null, true));
    }

    @ParameterizedTest
    @MethodSource
    void validateTest(boolean useAbsolutePermalink, URL externalUrl, boolean valid) {
        var properties = new HaloProperties();
        properties.setUseAbsolutePermalink(useAbsolutePermalink);
        properties.setExternalUrl(externalUrl);
        var errors = new SimpleErrors(properties);
        properties.validate(properties, errors);
        Assertions.assertEquals(valid, !errors.hasErrors());
    }

    @Test
    void validateTrustedProxies() {
        var validProperties = new HaloProperties();
        validProperties.getProxy().setTrustedProxies(List.of("127.0.0.1", "10.0.0.0/8", "2001:db8::/32"));
        var validErrors = new BeanPropertyBindingResult(validProperties, "halo");
        validProperties.validate(validProperties, validErrors);
        Assertions.assertFalse(validErrors.hasErrors());

        var invalidProperties = new HaloProperties();
        invalidProperties.getProxy().setTrustedProxies(List.of("127.0.0.1", "invalid-cidr/99"));
        var invalidErrors = new BeanPropertyBindingResult(invalidProperties, "halo");
        invalidProperties.validate(invalidProperties, invalidErrors);
        Assertions.assertTrue(invalidErrors.hasFieldErrors("proxy.trustedProxies[1]"));
    }
}
