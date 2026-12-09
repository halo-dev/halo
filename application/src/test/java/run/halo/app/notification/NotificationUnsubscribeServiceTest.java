package run.halo.app.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.jwk.KeyUse;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import java.net.URI;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import run.halo.app.infra.ExternalUrlSupplier;
import run.halo.app.notification.store.NotificationUnsubscriptionStore;
import run.halo.app.security.authentication.CryptoService;

/** Tests for {@link NotificationUnsubscribeService}. */
@ExtendWith(MockitoExtension.class)
class NotificationUnsubscribeServiceTest {

    @Mock
    CryptoService cryptoService;

    @Mock
    ExternalUrlSupplier externalUrlSupplier;

    @Mock
    NotificationUnsubscriptionStore unsubscriptionStore;

    @Mock
    UserNotificationPreferenceService preferenceService;

    NotificationUnsubscribeService unsubscribeService;

    @BeforeEach
    void setUp() throws Exception {
        var rsaKey = new RSAKeyGenerator(2048)
                .keyID("test-kid")
                .keyUse(KeyUse.SIGNATURE)
                .algorithm(JWSAlgorithm.RS256)
                .generate();
        when(cryptoService.getJwk()).thenReturn(rsaKey);
        unsubscribeService = new NotificationUnsubscribeService(
                cryptoService, externalUrlSupplier, unsubscriptionStore, preferenceService);
    }

    @Test
    void buildsAndVerifiesSignedUnsubscribeUrl() throws Exception {
        when(externalUrlSupplier.getRaw())
                .thenReturn(URI.create("https://blog.example.com").toURL());

        var url = unsubscribeService.buildUnsubscribeUrl("alice", "new-comment-on-post");
        assertThat(url)
                .startsWith("https://blog.example.com/apis/api.notification.halo.run/v1beta1/unsubscribe?token=");

        var token = url.substring(url.indexOf("token=") + "token=".length());
        var verified = unsubscribeService.verifyToken(token);
        assertThat(verified)
                .contains(new NotificationUnsubscribeService.UnsubscribeTarget("alice", "new-comment-on-post"));
    }

    @Test
    void rejectsTamperedOrInvalidToken() {
        var token = unsubscribeService.generateToken("alice", "new-comment-on-post");
        var tampered = token.substring(0, token.length() - 4) + "AAAA";

        assertThat(unsubscribeService.verifyToken(tampered)).isEmpty();
        assertThat(unsubscribeService.verifyToken("not-a-jwt")).isEmpty();

        StepVerifier.create(unsubscribeService.unsubscribeByToken(tampered))
                .expectNext(false)
                .verifyComplete();
        verifyNoInteractions(unsubscriptionStore, preferenceService);
    }

    @Test
    void unsubscribesAnonymousRecipientViaStore() {
        var anonymous = UserIdentity.anonymousWithEmail("guest@example.com").name();
        var token = unsubscribeService.generateToken(anonymous, "someone-replied-to-you");
        when(unsubscriptionStore.unsubscribe(anonymous, "someone-replied-to-you"))
                .thenReturn(Mono.empty());

        StepVerifier.create(unsubscribeService.unsubscribeByToken(token))
                .expectNext(true)
                .verifyComplete();

        verify(unsubscriptionStore).unsubscribe(anonymous, "someone-replied-to-you");
        verifyNoInteractions(preferenceService);
    }

    @Test
    void unsubscribesRegisteredUserByClearingPreferenceNotifiers() {
        var token = unsubscribeService.generateToken("alice", "new-comment-on-post");
        var existing = new UserNotificationPreference();
        var setting = new UserNotificationPreference.NotifierSetting();
        setting.setNotifiers(Set.of("default-email-notifier"));
        existing.getReasonTypeNotifier().put("new-comment-on-post", setting);

        when(preferenceService.getByUser("alice")).thenReturn(Mono.just(existing));
        when(preferenceService.saveByUser(eq("alice"), any())).thenReturn(Mono.empty());

        StepVerifier.create(unsubscribeService.unsubscribeByToken(token))
                .expectNext(true)
                .verifyComplete();

        var captor = ArgumentCaptor.forClass(UserNotificationPreference.class);
        verify(preferenceService).saveByUser(eq("alice"), captor.capture());
        assertThat(captor.getValue().getReasonTypeNotifier().getNotifiers("new-comment-on-post"))
                .isEmpty();
        verifyNoInteractions(unsubscriptionStore);
    }
}
