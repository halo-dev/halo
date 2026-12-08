package run.halo.app.notification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.node.JsonNodeFactory;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import run.halo.app.core.extension.User;
import run.halo.app.core.extension.notification.NotificationTemplate;
import run.halo.app.core.extension.notification.NotifierDescriptor;
import run.halo.app.core.extension.notification.Reason;
import run.halo.app.core.extension.notification.ReasonType;
import run.halo.app.core.extension.notification.Subscription;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.ReactiveExtensionClient;
import run.halo.app.infra.SystemConfigFetcher;
import run.halo.app.infra.SystemSetting;
import run.halo.app.infra.exception.NotFoundException;
import run.halo.app.notification.store.NotificationRecord;
import run.halo.app.notification.store.NotificationStore;
import run.halo.app.notification.store.NotificationUnsubscriptionStore;

/**
 * Tests for {@link DefaultNotificationCenter}.
 *
 * @author guqing
 * @since 2.10.0
 */
@ExtendWith(MockitoExtension.class)
class DefaultNotificationCenterTest {

    @Mock
    ReactiveExtensionClient client;

    @Mock
    NotificationSender notificationSender;

    @Mock
    NotifierConfigStore notifierConfigStore;

    @Mock
    ReasonNotificationTemplateSelector notificationTemplateSelector;

    @Mock
    UserNotificationPreferenceService userNotificationPreferenceService;

    @Mock
    NotificationTemplateRender notificationTemplateRender;

    @Mock
    NotificationStore notificationStore;

    @Mock
    NotificationUnsubscriptionStore unsubscriptionStore;

    @Mock
    NotificationUnsubscribeService unsubscribeService;

    @Mock
    SystemConfigFetcher environmentFetcher;

    @InjectMocks
    DefaultNotificationCenter notificationCenter;

    @Test
    void shouldRenderOncePerRecipientAndDeliverToMultipleNotifiersAndInbox() {
        var reasonType = createReasonType("new-comment-on-post", List.of("postTitle"));
        var template = createTemplate("Title", "Raw", "<p>Html</p>");
        var emailDescriptor = createDescriptor("default-email-notifier", "email-ext");
        var wecomDescriptor = createDescriptor("wecom-notifier", "wecom-ext");
        var user = new User();
        user.setMetadata(new Metadata());
        user.getMetadata().setName("alice");

        var preference = new UserNotificationPreference();
        var setting = new UserNotificationPreference.NotifierSetting();
        setting.setNotifiers(Set.of("default-email-notifier", "wecom-notifier"));
        preference.getReasonTypeNotifier().put("new-comment-on-post", setting);

        when(client.fetch(ReasonType.class, "new-comment-on-post")).thenReturn(Mono.just(reasonType));
        when(environmentFetcher.getBasic()).thenReturn(Mono.just(new SystemSetting.Basic()));
        when(notificationTemplateSelector.select(eq("new-comment-on-post"), any(Locale.class)))
                .thenReturn(Mono.just(template));
        when(userNotificationPreferenceService.getByUser("alice")).thenReturn(Mono.just(preference));
        when(client.fetch(NotifierDescriptor.class, "default-email-notifier")).thenReturn(Mono.just(emailDescriptor));
        when(client.fetch(NotifierDescriptor.class, "wecom-notifier")).thenReturn(Mono.just(wecomDescriptor));
        when(unsubscribeService.buildUnsubscribeUrl("alice", "new-comment-on-post"))
                .thenReturn("https://example.com/unsubscribe?token=abc");
        when(notificationTemplateRender.render(eq("Title"), any())).thenReturn(Mono.just("Rendered Title"));
        when(notificationTemplateRender.render(eq("Raw"), any())).thenReturn(Mono.just("Rendered Raw"));
        when(notificationTemplateRender.render(eq("<p>Html</p>"), any())).thenReturn(Mono.just("<p>Rendered Html</p>"));
        when(notifierConfigStore.fetchSenderConfig(anyString()))
                .thenReturn(Mono.just(JsonNodeFactory.instance.objectNode()));
        when(notificationSender.sendNotification(anyString(), any())).thenReturn(Mono.empty());
        when(client.fetch(User.class, "alice")).thenReturn(Mono.just(user));
        when(notificationStore.insert(any(NotificationRecord.class))).thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        var request = NotificationRequest.builder()
                .reasonType("new-comment-on-post")
                .recipient(UserIdentity.of("alice"))
                .attribute("postTitle", "Hello")
                .build();

        StepVerifier.create(notificationCenter.send(request)).verifyComplete();

        // Template is rendered only ONCE per recipient even with 2 notifiers
        verify(notificationTemplateRender, times(1)).render(eq("Title"), any());
        verify(notificationTemplateRender, times(1)).render(eq("Raw"), any());
        verify(notificationTemplateRender, times(1)).render(eq("<p>Html</p>"), any());

        verify(notificationSender).sendNotification(eq("email-ext"), any(NotificationContext.class));
        verify(notificationSender).sendNotification(eq("wecom-ext"), any(NotificationContext.class));

        var recordCaptor = ArgumentCaptor.forClass(NotificationRecord.class);
        verify(notificationStore).insert(recordCaptor.capture());
        var saved = recordCaptor.getValue();
        assertThat(saved.getRecipient()).isEqualTo("alice");
        assertThat(saved.getReasonType()).isEqualTo("new-comment-on-post");
        assertThat(saved.getTitle()).isEqualTo("Rendered Title");
        assertThat(saved.getRawContent()).isEqualTo("Rendered Raw");
        assertThat(saved.getHtmlContent()).isEqualTo("<p>Rendered Html</p>");
        assertThat(saved.isUnread()).isTrue();
    }

    @Test
    void shouldSkipAnonymousRecipientWhoUnsubscribed() {
        var reasonType = createReasonType("someone-replied-to-you", List.of());
        var template = createTemplate("Title", "Raw", "<p>Html</p>");
        var anonymous = UserIdentity.anonymousWithEmail("guest@example.com");

        when(client.fetch(ReasonType.class, "someone-replied-to-you")).thenReturn(Mono.just(reasonType));
        when(environmentFetcher.getBasic()).thenReturn(Mono.just(new SystemSetting.Basic()));
        when(notificationTemplateSelector.select(eq("someone-replied-to-you"), any(Locale.class)))
                .thenReturn(Mono.just(template));
        when(unsubscriptionStore.isUnsubscribed(anonymous.name(), "someone-replied-to-you"))
                .thenReturn(Mono.just(true));

        var request = NotificationRequest.builder()
                .reasonType("someone-replied-to-you")
                .recipient(anonymous)
                .build();

        StepVerifier.create(notificationCenter.send(request)).verifyComplete();

        verify(notificationSender, never()).sendNotification(anyString(), any());
        verify(notificationStore, never()).insert(any());
    }

    @Test
    void shouldBypassPreferencesAndSkipInboxAndUnsubscribeUrlForTransactionalNotification() {
        var reasonType = createReasonType("email-verification", List.of("code"));
        var template = createTemplate("Code", "Raw", "<p>Code</p>");
        var emailDescriptor = createDescriptor("default-email-notifier", "email-ext");
        var anonymous = UserIdentity.anonymousWithEmail("user@example.com");

        when(client.fetch(ReasonType.class, "email-verification")).thenReturn(Mono.just(reasonType));
        when(environmentFetcher.getBasic()).thenReturn(Mono.just(new SystemSetting.Basic()));
        when(notificationTemplateSelector.select(eq("email-verification"), any(Locale.class)))
                .thenReturn(Mono.just(template));
        when(client.fetch(NotifierDescriptor.class, "default-email-notifier")).thenReturn(Mono.just(emailDescriptor));
        when(notificationTemplateRender.render(anyString(), any())).thenReturn(Mono.just("rendered"));
        when(notifierConfigStore.fetchSenderConfig("default-email-notifier"))
                .thenReturn(Mono.just(JsonNodeFactory.instance.objectNode()));
        when(notificationSender.sendNotification(eq("email-ext"), any())).thenReturn(Mono.empty());

        var request = NotificationRequest.builder()
                .reasonType("email-verification")
                .recipient(anonymous)
                .attribute("code", "123456")
                .transactional(true)
                .build();

        StepVerifier.create(notificationCenter.send(request)).verifyComplete();

        verify(unsubscriptionStore, never()).isUnsubscribed(anyString(), anyString());
        verify(userNotificationPreferenceService, never()).getByUser(anyString());
        verify(unsubscribeService, never()).buildUnsubscribeUrl(anyString(), anyString());
        verify(notificationStore, never()).insert(any());

        var contextCaptor = ArgumentCaptor.forClass(NotificationContext.class);
        verify(notificationSender).sendNotification(eq("email-ext"), contextCaptor.capture());
        assertThat(contextCaptor.getValue().getMessage().getPayload().getAttributes())
                .doesNotContainKey("unsubscribeUrl")
                .containsEntry("code", "123456");
    }

    @Test
    void shouldFailWhenReasonTypeNotFoundOrRequiredPropertyMissing() {
        when(client.fetch(ReasonType.class, "missing")).thenReturn(Mono.empty());
        var missingRequest = NotificationRequest.builder()
                .reasonType("missing")
                .recipient(UserIdentity.of("alice"))
                .build();
        StepVerifier.create(notificationCenter.send(missingRequest))
                .expectError(NotFoundException.class)
                .verify();

        var reasonType = createReasonType("with-required", List.of("requiredProp"));
        when(client.fetch(ReasonType.class, "with-required")).thenReturn(Mono.just(reasonType));
        var invalidRequest = NotificationRequest.builder()
                .reasonType("with-required")
                .recipient(UserIdentity.of("alice"))
                .build();
        StepVerifier.create(notificationCenter.send(invalidRequest))
                .expectError(IllegalArgumentException.class)
                .verify();
    }

    @Test
    @SuppressWarnings("removal")
    void deprecatedMethodsShouldCompleteSafelyWithoutPersistence() {
        StepVerifier.create(notificationCenter.notify(new Reason())).verifyComplete();
        StepVerifier.create(
                        notificationCenter.subscribe(new Subscription.Subscriber(), new Subscription.InterestReason()))
                .assertNext(sub -> assertThat(sub.getMetadata().getName()).startsWith("subscription-"))
                .verifyComplete();
        StepVerifier.create(notificationCenter.unsubscribe(new Subscription.Subscriber()))
                .verifyComplete();
        StepVerifier.create(notificationCenter.unsubscribe(
                        new Subscription.Subscriber(), new Subscription.InterestReason()))
                .verifyComplete();
        verify(client, never()).create(any());
    }

    private static ReasonType createReasonType(String name, List<String> requiredProps) {
        var reasonType = new ReasonType();
        reasonType.setMetadata(new Metadata());
        reasonType.getMetadata().setName(name);
        var spec = new ReasonType.Spec();
        spec.setDisplayName(name);
        spec.setDescription(name);
        spec.setProperties(requiredProps.stream()
                .map(p -> {
                    var prop = new ReasonType.ReasonProperty();
                    prop.setName(p);
                    prop.setType("string");
                    prop.setOptional(false);
                    return prop;
                })
                .toList());
        reasonType.setSpec(spec);
        return reasonType;
    }

    private static NotificationTemplate createTemplate(String title, String rawBody, String htmlBody) {
        var template = new NotificationTemplate();
        template.setSpec(new NotificationTemplate.Spec());
        var content = new NotificationTemplate.Template();
        content.setTitle(title);
        content.setRawBody(rawBody);
        content.setHtmlBody(htmlBody);
        template.getSpec().setTemplate(content);
        return template;
    }

    private static NotifierDescriptor createDescriptor(String name, String extName) {
        var descriptor = new NotifierDescriptor();
        descriptor.setMetadata(new Metadata());
        descriptor.getMetadata().setName(name);
        var spec = new NotifierDescriptor.Spec();
        spec.setDisplayName(name);
        spec.setNotifierExtName(extName);
        var senderRef = new NotifierDescriptor.SettingRef();
        senderRef.setName("setting-" + name);
        senderRef.setGroup("sender");
        spec.setSenderSettingRef(senderRef);
        descriptor.setSpec(spec);
        return descriptor;
    }
}
