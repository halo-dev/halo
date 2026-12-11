package run.halo.app.notification;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.Optional;
import java.util.Set;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;
import org.springframework.util.Assert;
import org.springframework.web.util.UriComponentsBuilder;
import reactor.core.publisher.Mono;
import run.halo.app.infra.ExternalUrlSupplier;
import run.halo.app.infra.utils.JacksonUtils;
import run.halo.app.notification.store.NotificationUnsubscriptionStore;
import run.halo.app.security.authentication.CryptoService;

/**
 * Generates and verifies stateless HMAC-SHA256 signed unsubscribe tokens and applies recipient opt-outs.
 *
 * @since 2.28.0
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationUnsubscribeService {

    public static final String UNSUBSCRIBE_PATH = "/apis/api.notification.halo.run/v1beta1/unsubscribe";
    private static final String TOKEN_VERSION = "v1";
    private static final String KEY_DERIVATION_DOMAIN = "halo-notification-unsubscribe:";
    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final Base64.Encoder BASE64_URL_ENCODER =
            Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder BASE64_URL_DECODER = Base64.getUrlDecoder();

    private final CryptoService cryptoService;
    private final ExternalUrlSupplier externalUrlSupplier;
    private final NotificationUnsubscriptionStore unsubscriptionStore;
    private final UserNotificationPreferenceService userNotificationPreferenceService;

    /** Generates a signed unsubscribe token for the given recipient and reason type. */
    public String generateToken(String recipient, String reasonType) {
        Assert.hasText(recipient, "Recipient must not be blank");
        Assert.hasText(reasonType, "Reason type must not be blank");
        var payloadBytes = JacksonUtils.MAPPER.writeValueAsBytes(new TokenPayload(recipient, reasonType));
        var encodedPayload = BASE64_URL_ENCODER.encodeToString(payloadBytes);
        var signingInput = TOKEN_VERSION + "." + encodedPayload;
        var signature = BASE64_URL_ENCODER.encodeToString(sign(signingInput));
        return signingInput + "." + signature;
    }

    /** Builds a full unsubscribe URL containing a signed token. */
    public String buildUnsubscribeUrl(String recipient, String reasonType) {
        var token = generateToken(recipient, reasonType);
        var externalUrl = externalUrlSupplier.getRaw();
        if (externalUrl == null) {
            return UriComponentsBuilder.fromPath(UNSUBSCRIBE_PATH)
                    .queryParam("token", token)
                    .build()
                    .toUriString();
        }
        var baseUrl = StringUtils.stripEnd(externalUrl.toString(), "/");
        return UriComponentsBuilder.fromUriString(baseUrl)
                .path(UNSUBSCRIBE_PATH)
                .queryParam("token", token)
                .build()
                .toUriString();
    }

    /** Parses and verifies a signed unsubscribe token. */
    public Optional<UnsubscribeTarget> verifyToken(String token) {
        if (StringUtils.isBlank(token)) {
            return Optional.empty();
        }
        var parts = token.split("\\.", -1);
        if (parts.length != 3 || !TOKEN_VERSION.equals(parts[0]) || parts[1].isEmpty() || parts[2].isEmpty()) {
            return Optional.empty();
        }
        try {
            var providedSignature = BASE64_URL_DECODER.decode(parts[2]);
            var expectedSignature = sign(parts[0] + "." + parts[1]);
            if (!MessageDigest.isEqual(expectedSignature, providedSignature)) {
                return Optional.empty();
            }
            var payloadBytes = BASE64_URL_DECODER.decode(parts[1]);
            var payload = JacksonUtils.MAPPER.readValue(payloadBytes, TokenPayload.class);
            if (payload == null || StringUtils.isBlank(payload.rcp()) || StringUtils.isBlank(payload.rt())) {
                return Optional.empty();
            }
            return Optional.of(new UnsubscribeTarget(payload.rcp(), payload.rt()));
        } catch (RuntimeException e) {
            log.debug("Invalid notification unsubscribe token", e);
            return Optional.empty();
        }
    }

    /**
     * Verifies the unsubscribe token and opts the recipient out of the target reason type.
     *
     * <p>Registered users have their notification preference for that reason type cleared (so the change is reflected
     * in their profile preferences and can be re-enabled at any time); anonymous email recipients are recorded in
     * {@link NotificationUnsubscriptionStore}.
     */
    public Mono<Boolean> unsubscribeByToken(String token) {
        var targetOpt = verifyToken(token);
        if (targetOpt.isEmpty()) {
            return Mono.just(false);
        }
        var target = targetOpt.get();
        var identity = UserIdentity.of(target.recipient());
        if (identity.isAnonymous()) {
            return unsubscriptionStore
                    .unsubscribe(target.recipient(), target.reasonType())
                    .thenReturn(true);
        }
        return userNotificationPreferenceService
                .getByUser(target.recipient())
                .flatMap(preference -> {
                    var setting = new UserNotificationPreference.NotifierSetting();
                    setting.setNotifiers(Set.of());
                    preference.getReasonTypeNotifier().put(target.reasonType(), setting);
                    return userNotificationPreferenceService.saveByUser(target.recipient(), preference);
                })
                .thenReturn(true);
    }

    private byte[] sign(String signingInput) {
        var keyId = cryptoService.getKeyId();
        Assert.hasText(keyId, "CryptoService key ID must not be blank");
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            var derivedKey = digest.digest((KEY_DERIVATION_DOMAIN + keyId).getBytes(StandardCharsets.UTF_8));
            var mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(derivedKey, HMAC_ALGORITHM));
            return mac.doFinal(signingInput.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Failed to sign notification unsubscribe token", e);
        }
    }

    private record TokenPayload(String rcp, String rt) {}

    public record UnsubscribeTarget(String recipient, String reasonType) {}
}
