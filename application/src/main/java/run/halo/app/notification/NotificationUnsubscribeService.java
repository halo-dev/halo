package run.halo.app.notification;

import static org.apache.commons.lang3.ObjectUtils.defaultIfNull;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.crypto.RSASSAVerifier;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.net.URI;
import java.text.ParseException;
import java.util.Date;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;
import org.springframework.util.Assert;
import org.springframework.web.util.UriComponentsBuilder;
import reactor.core.publisher.Mono;
import run.halo.app.infra.ExternalUrlSupplier;
import run.halo.app.notification.store.NotificationUnsubscriptionStore;
import run.halo.app.security.authentication.CryptoService;

/**
 * Generates and verifies stateless signed unsubscribe tokens and applies recipient opt-outs.
 *
 * @since 2.28.0
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationUnsubscribeService {

    public static final String UNSUBSCRIBE_PATH = "/apis/api.notification.halo.run/v1beta1/unsubscribe";
    private static final String TOKEN_TYPE = "halo-notification-unsubscribe";
    private static final String CLAIM_RECIPIENT = "rcp";
    private static final String CLAIM_REASON_TYPE = "rt";

    private final CryptoService cryptoService;
    private final ExternalUrlSupplier externalUrlSupplier;
    private final NotificationUnsubscriptionStore unsubscriptionStore;
    private final UserNotificationPreferenceService userNotificationPreferenceService;

    /** Generates a signed unsubscribe token for the given recipient and reason type. */
    public String generateToken(String recipient, String reasonType) {
        Assert.hasText(recipient, "Recipient must not be blank");
        Assert.hasText(reasonType, "Reason type must not be blank");
        try {
            var rsaKey = getRsaKey();
            var header = new JWSHeader.Builder(JWSAlgorithm.RS256)
                    .type(new JOSEObjectType(TOKEN_TYPE))
                    .keyID(rsaKey.getKeyID())
                    .build();
            var claims = new JWTClaimsSet.Builder()
                    .claim(CLAIM_RECIPIENT, recipient)
                    .claim(CLAIM_REASON_TYPE, reasonType)
                    .issueTime(new Date())
                    .build();
            var signedJwt = new SignedJWT(header, claims);
            signedJwt.sign(new RSASSASigner(rsaKey));
            return signedJwt.serialize();
        } catch (JOSEException e) {
            throw new IllegalStateException("Failed to sign notification unsubscribe token", e);
        }
    }

    /** Builds a full unsubscribe URL containing a signed token. */
    public String buildUnsubscribeUrl(String recipient, String reasonType) {
        var token = generateToken(recipient, reasonType);
        var externalUrl = defaultIfNull(externalUrlSupplier.getRaw(), URI.create("/"));
        return UriComponentsBuilder.fromUriString(externalUrl.toString())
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
        try {
            var signedJwt = SignedJWT.parse(token);
            var type = signedJwt.getHeader().getType();
            if (type == null || !TOKEN_TYPE.equals(type.getType())) {
                return Optional.empty();
            }
            var verifier = new RSASSAVerifier(getRsaKey().toRSAPublicKey());
            if (!signedJwt.verify(verifier)) {
                return Optional.empty();
            }
            var claims = signedJwt.getJWTClaimsSet();
            var recipient = claims.getStringClaim(CLAIM_RECIPIENT);
            var reasonType = claims.getStringClaim(CLAIM_REASON_TYPE);
            if (StringUtils.isBlank(recipient) || StringUtils.isBlank(reasonType)) {
                return Optional.empty();
            }
            return Optional.of(new UnsubscribeTarget(recipient, reasonType));
        } catch (ParseException | JOSEException e) {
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

    private RSAKey getRsaKey() {
        var jwk = cryptoService.getJwk();
        if (jwk instanceof RSAKey rsaKey) {
            return rsaKey;
        }
        throw new IllegalStateException("Expected RSA JWK from CryptoService, but got: " + jwk.getKeyType());
    }

    public record UnsubscribeTarget(String recipient, String reasonType) {}
}
