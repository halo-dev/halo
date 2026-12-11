package run.halo.app.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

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
    void setUp() {
        lenient().when(cryptoService.getKeyId()).thenReturn("test-persisted-key-id-sha256");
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
        assertThat(token).startsWith("v1.");
        assertThat(token.length()).isLessThan(200);
        var verified = unsubscribeService.verifyToken(token);
        assertThat(verified)
                .contains(new NotificationUnsubscribeService.UnsubscribeTarget("alice", "new-comment-on-post"));
    }

    @Test
    void buildsCleanUnsubscribeUrlWithoutDoubleSlashesWhenExternalUrlIsNullOrHasTrailingSlash() throws Exception {
        when(externalUrlSupplier.getRaw()).thenReturn(null);
        var relativeUrl = unsubscribeService.buildUnsubscribeUrl("alice", "new-comment-on-post");
        assertThat(relativeUrl).startsWith("/apis/api.notification.halo.run/v1beta1/unsubscribe?token=");
        assertThat(relativeUrl).doesNotStartWith("//");

        when(externalUrlSupplier.getRaw())
                .thenReturn(URI.create("https://blog.example.com/").toURL());
        var trailingSlashUrl = unsubscribeService.buildUnsubscribeUrl("alice", "new-comment-on-post");
        assertThat(trailingSlashUrl)
                .startsWith("https://blog.example.com/apis/api.notification.halo.run/v1beta1/unsubscribe?token=");
        assertThat(trailingSlashUrl).doesNotContain(".com//apis");
    }

    @Test
    void rejectsTamperedOrInvalidToken() {
        var token = unsubscribeService.generateToken("alice", "new-comment-on-post");
        var tamperedSig = token.substring(0, token.length() - 4) + "AAAA";
        var wrongVersion = "v2" + token.substring(2);

        assertThat(unsubscribeService.verifyToken(tamperedSig)).isEmpty();
        assertThat(unsubscribeService.verifyToken(wrongVersion)).isEmpty();
        assertThat(unsubscribeService.verifyToken("not-a-token")).isEmpty();
        assertThat(unsubscribeService.verifyToken("v1..")).isEmpty();
        assertThat(unsubscribeService.verifyToken("   ")).isEmpty();

        StepVerifier.create(unsubscribeService.unsubscribeByToken(tamperedSig))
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
