package run.halo.app.notification;

import static org.apache.commons.lang3.ObjectUtils.defaultIfNull;
import static org.apache.commons.lang3.StringUtils.defaultString;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.Assert;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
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
 * Default implementation of {@link NotificationCenter}.
 *
 * <p>Delivers direct {@link NotificationRequest}s without persisting {@link Reason} or {@link Subscription} extensions:
 * templates are selected once per request, rendered once per recipient, stored in the dedicated {@code notifications}
 * table for registered users, and dispatched asynchronously to enabled {@link ReactiveNotifier} channels.
 *
 * @author guqing
 * @since 2.10.0
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DefaultNotificationCenter implements NotificationCenter {

    private final ReactiveExtensionClient client;
    private final NotificationSender notificationSender;
    private final NotifierConfigStore notifierConfigStore;
    private final ReasonNotificationTemplateSelector notificationTemplateSelector;
    private final UserNotificationPreferenceService userNotificationPreferenceService;
    private final NotificationTemplateRender notificationTemplateRender;
    private final NotificationStore notificationStore;
    private final NotificationUnsubscriptionStore unsubscriptionStore;
    private final NotificationUnsubscribeService unsubscribeService;
    private final SystemConfigFetcher environmentFetcher;

    @Override
    public Mono<Void> send(NotificationRequest request) {
        Assert.notNull(request, "NotificationRequest must not be null");
        var reasonTypeName = request.reasonType();
        return validateReasonType(request)
                .then(Mono.defer(() -> getSystemLocale()
                        .flatMap(locale -> notificationTemplateSelector.select(reasonTypeName, locale))))
                .flatMap(template -> Flux.fromIterable(request.recipients())
                        .flatMap(recipient -> dispatchToRecipient(request, template, recipient))
                        .then());
    }

    @Override
    @Deprecated(since = "2.28.0", forRemoval = true)
    public Mono<Void> notify(Reason reason) {
        log.warn("NotificationCenter#notify(Reason) is deprecated and no longer delivers notifications because "
                + "subscriptions have been removed. Please migrate to NotificationCenter#send(NotificationRequest).");
        return Mono.empty();
    }

    @Override
    @Deprecated(since = "2.28.0", forRemoval = true)
    public Mono<Subscription> subscribe(Subscription.Subscriber subscriber, Subscription.InterestReason reason) {
        log.warn("NotificationCenter#subscribe is deprecated and is a no-op because subscriptions have been removed. "
                + "Please migrate to NotificationCenter#send(NotificationRequest).");
        var subscription = new Subscription();
        subscription.setMetadata(new Metadata());
        subscription.getMetadata().setName("subscription-" + UUID.randomUUID());
        subscription.setSpec(new Subscription.Spec());
        subscription.getSpec().setSubscriber(subscriber);
        subscription.getSpec().setReason(reason);
        subscription.getSpec().setUnsubscribeToken(Subscription.generateUnsubscribeToken());
        return Mono.just(subscription);
    }

    @Override
    @Deprecated(since = "2.28.0", forRemoval = true)
    public Mono<Void> unsubscribe(Subscription.Subscriber subscriber) {
        log.warn(
                "NotificationCenter#unsubscribe is deprecated and is a no-op because subscriptions have been removed.");
        return Mono.empty();
    }

    @Override
    @Deprecated(since = "2.28.0", forRemoval = true)
    public Mono<Void> unsubscribe(Subscription.Subscriber subscriber, Subscription.InterestReason reason) {
        log.warn(
                "NotificationCenter#unsubscribe is deprecated and is a no-op because subscriptions have been removed.");
        return Mono.empty();
    }

    Mono<ReasonType> validateReasonType(NotificationRequest request) {
        var reasonTypeName = request.reasonType();
        return client.fetch(ReasonType.class, reasonTypeName)
                .switchIfEmpty(Mono.error(new NotFoundException(
                        "ReasonType [" + reasonTypeName + "] not found, do you forget to register it?")))
                .doOnNext(reasonType -> {
                    var valueMap = request.attributes();
                    var properties =
                            defaultIfNull(reasonType.getSpec().getProperties(), List.<ReasonType.ReasonProperty>of());
                    for (ReasonType.ReasonProperty property : properties) {
                        if (property.isOptional()) {
                            continue;
                        }
                        if (valueMap.get(property.getName()) == null) {
                            throw new IllegalArgumentException(
                                    "Reason property [" + property.getName() + "] is required.");
                        }
                    }
                });
    }

    Mono<Void> dispatchToRecipient(NotificationRequest request, NotificationTemplate template, UserIdentity recipient) {
        return resolveNotifiers(request, recipient).flatMap(notifierNames -> {
            if (notifierNames.isEmpty()) {
                return Mono.empty();
            }
            return Flux.fromIterable(notifierNames)
                    .flatMap(name -> client.fetch(NotifierDescriptor.class, name))
                    .collectList()
                    .filter(descriptors -> !descriptors.isEmpty())
                    .flatMap(descriptors -> renderContent(request, template, recipient)
                            .flatMap(rendered -> {
                                var timestamp = Instant.now();
                                var dispatchMono = Flux.fromIterable(descriptors)
                                        .flatMap(descriptor ->
                                                sendViaNotifier(request, recipient, descriptor, rendered, timestamp))
                                        .then();
                                if (request.transactional() || recipient.isAnonymous()) {
                                    return dispatchMono;
                                }
                                var inboxMono =
                                        createOnSiteNotification(request.reasonType(), recipient, rendered, timestamp);
                                return Mono.when(dispatchMono, inboxMono);
                            }));
        });
    }

    Mono<Set<String>> resolveNotifiers(NotificationRequest request, UserIdentity recipient) {
        if (request.transactional()) {
            return Mono.just(Set.of(UserNotificationPreference.DEFAULT_NOTIFIER));
        }
        var reasonType = request.reasonType();
        if (recipient.isAnonymous()) {
            return unsubscriptionStore
                    .isUnsubscribed(recipient.name(), reasonType)
                    .map(unsubscribed -> unsubscribed ? Set.of() : Set.of(UserNotificationPreference.DEFAULT_NOTIFIER));
        }
        return userNotificationPreferenceService
                .getByUser(recipient.name())
                .map(preference -> preference.getReasonTypeNotifier().getNotifiers(reasonType));
    }

    Mono<RenderedContent> renderContent(
            NotificationRequest request, NotificationTemplate template, UserIdentity recipient) {
        var templateContent = template.getSpec().getTemplate();
        var model = new ReasonAttributes();
        model.putAll(request.attributes());

        var subscriberInfo = new HashMap<String, Object>();
        if (recipient.isAnonymous()) {
            subscriberInfo.put("displayName", recipient.getEmail().orElse(recipient.name()));
        } else {
            subscriberInfo.put("displayName", "@" + recipient.name());
        }
        subscriberInfo.put("id", recipient.name());
        model.put("subscriber", subscriberInfo);

        if (!request.transactional()) {
            var unsubscribeUrl = unsubscribeService.buildUnsubscribeUrl(recipient.name(), request.reasonType());
            model.put("unsubscribeUrl", unsubscribeUrl);
        }

        var titleMono = notificationTemplateRender
                .render(templateContent.getTitle(), model)
                .defaultIfEmpty("");
        var rawBodyMono = notificationTemplateRender
                .render(templateContent.getRawBody(), model)
                .defaultIfEmpty("");
        var htmlBodyMono = notificationTemplateRender
                .render(templateContent.getHtmlBody(), model)
                .defaultIfEmpty("");

        return Mono.zip(titleMono, rawBodyMono, htmlBodyMono)
                .map(tuple -> new RenderedContent(
                        defaultString(tuple.getT1()),
                        defaultString(tuple.getT2()),
                        defaultString(tuple.getT3()),
                        model));
    }

    Mono<Void> sendViaNotifier(
            NotificationRequest request,
            UserIdentity recipient,
            NotifierDescriptor descriptor,
            RenderedContent rendered,
            Instant timestamp) {
        var notifierExtName = descriptor.getSpec().getNotifierExtName();
        return buildNotificationContext(request, recipient, descriptor, rendered, timestamp)
                .flatMap(context -> notificationSender
                        .sendNotification(notifierExtName, context)
                        .onErrorResume(throwable -> {
                            log.error(
                                    "Failed to send notification to recipient [{}] through notifier [{}]",
                                    recipient.name(),
                                    descriptor.getSpec().getDisplayName(),
                                    throwable);
                            return Mono.empty();
                        }))
                .then();
    }

    Mono<NotificationContext> buildNotificationContext(
            NotificationRequest request,
            UserIdentity recipient,
            NotifierDescriptor descriptor,
            RenderedContent rendered,
            Instant timestamp) {
        var descriptorName = descriptor.getMetadata().getName();
        var attributesCopy = new ReasonAttributes();
        attributesCopy.putAll(rendered.attributes());

        var payload = new NotificationContext.MessagePayload();
        payload.setTitle(rendered.title());
        payload.setRawBody(rendered.rawBody());
        payload.setHtmlBody(rendered.htmlBody());
        payload.setAttributes(attributesCopy);

        var message = new NotificationContext.Message();
        message.setRecipient(recipient.name());
        message.setPayload(payload);
        message.setTimestamp(timestamp);
        if (request.subject() != null) {
            message.setSubject(NotificationContext.Subject.builder()
                    .apiVersion(request.subject().getApiVersion())
                    .kind(request.subject().getKind())
                    .name(request.subject().getName())
                    .title(request.subject().getTitle())
                    .url(request.subject().getUrl())
                    .build());
        }

        var context = new NotificationContext();
        context.setMessage(message);

        Mono<Void> receiverConfigMono = Optional.ofNullable(descriptor.getSpec().getReceiverSettingRef())
                .map(ref -> notifierConfigStore
                        .fetchReceiverConfig(descriptorName)
                        .doOnNext(context::setReceiverConfig)
                        .then())
                .orElse(Mono.empty());

        Mono<Void> senderConfigMono = Optional.ofNullable(descriptor.getSpec().getSenderSettingRef())
                .map(ref -> notifierConfigStore
                        .fetchSenderConfig(descriptorName)
                        .doOnNext(context::setSenderConfig)
                        .then())
                .orElse(Mono.empty());

        return Mono.when(receiverConfigMono, senderConfigMono).thenReturn(context);
    }

    Mono<NotificationRecord> createOnSiteNotification(
            String reasonType, UserIdentity recipient, RenderedContent rendered, Instant timestamp) {
        return client.fetch(User.class, recipient.name()).flatMap(user -> {
            var record = NotificationRecord.builder()
                    .name(UUID.randomUUID().toString())
                    .recipient(recipient.name())
                    .reasonType(reasonType)
                    .title(rendered.title())
                    .rawContent(rendered.rawBody())
                    .htmlContent(rendered.htmlBody())
                    .unread(true)
                    .createdAt(timestamp)
                    .build();
            return notificationStore.insert(record);
        });
    }

    Mono<Locale> getSystemLocale() {
        return environmentFetcher
                .getBasic()
                .map(SystemSetting.Basic::useSystemLocale)
                .map(localeOpt -> localeOpt.orElse(Locale.getDefault()))
                .defaultIfEmpty(Locale.getDefault());
    }

    record RenderedContent(String title, String rawBody, String htmlBody, ReasonAttributes attributes) {}
}
