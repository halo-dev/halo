package run.halo.app.infra.properties;

import static org.springframework.security.web.server.header.ReferrerPolicyServerHttpHeadersWriter.ReferrerPolicy.STRICT_ORIGIN_WHEN_CROSS_ORIGIN;

import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import lombok.Data;
import org.springframework.boot.actuate.autoconfigure.endpoint.web.CorsEndpointProperties;
import org.springframework.security.web.server.header.ReferrerPolicyServerHttpHeadersWriter.ReferrerPolicy;
import org.springframework.security.web.server.header.XFrameOptionsServerHttpHeadersWriter.Mode;

@Data
public class SecurityProperties {

    private final FrameOptions frameOptions = new FrameOptions();

    private final ReferrerOptions referrerOptions = new ReferrerOptions();

    private final CorsOptions corsOptions = new CorsOptions();

    private final RememberMeOptions rememberMe = new RememberMeOptions();

    private final TwoFactorAuthOptions twoFactorAuth = new TwoFactorAuthOptions();

    private final SudoOptions sudo = new SudoOptions();

    private final BasicAuthOptions basicAuth = new BasicAuthOptions();

    private final List<PasswordResetMethod> passwordResetMethods = new ArrayList<>();

    @Data
    public static class BasicAuthOptions {
        /** Whether basic authentication is disabled. */
        private boolean disabled = true;
    }

    @Data
    public static class TwoFactorAuthOptions {

        /** Whether two-factor authentication is disabled. */
        private boolean disabled;
    }

    @Data
    public static class SudoOptions {

        /** Whether sudo confirmation for sensitive operations is disabled. */
        private boolean disabled = false;
    }

    @Data
    public static class CorsOptions {

        private boolean disabled;

        private final List<CorsConfig> configs = new ArrayList<>();
    }

    @Data
    public static class CorsConfig {

        private String pathPattern;

        private CorsEndpointProperties config;
    }

    @Data
    public static class FrameOptions {

        private boolean disabled;

        private Mode mode = Mode.SAMEORIGIN;
    }

    @Data
    public static class ReferrerOptions {

        private ReferrerPolicy policy = STRICT_ORIGIN_WHEN_CROSS_ORIGIN;
    }

    @Data
    public static class RememberMeOptions {
        private Duration tokenValidity = Duration.ofDays(14);

        /**
         * Minimum interval between token rotations. Requests arriving within this duration after the last rotation will
         * reuse the existing token instead of generating a new one, reducing unnecessary rotations and preventing
         * false-positive cookie theft detection from stale cookies on other devices.
         */
        private Duration rotationCooldown = Duration.ofMinutes(5);
    }

    @Data
    public static class PasswordResetMethod {

        private String name;

        private URI href;

        private URI icon;
    }
}
