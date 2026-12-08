package run.halo.app.security.sudo;

import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import run.halo.app.core.extension.User;
import run.halo.app.extension.GroupVersion;
import run.halo.app.notification.NotificationCenter;
import run.halo.app.notification.NotificationContext;
import run.halo.app.notification.UserIdentity;

/**
 * Email one-time code sudo confirmation.
 *
 * @author johnniang
 * @since 2.27.0
 */
@Slf4j
@Component
@Order(1)
class EmailSudoVerificationProvider implements SudoVerificationProvider {

    static final String METHOD = "email";
    static final String SUDO_EMAIL_CODE_REASON_TYPE = "sudo-email-code";

    private final InMemorySudoCodeStore codeStore;
    private final NotificationCenter notificationCenter;

    EmailSudoVerificationProvider(InMemorySudoCodeStore codeStore, NotificationCenter notificationCenter) {
        this.codeStore = codeStore;
        this.notificationCenter = notificationCenter;
    }

    @Override
    public String method() {
        return METHOD;
    }

    @Override
    public boolean canSendCode() {
        return true;
    }

    @Override
    public Mono<Boolean> supports(User user) {
        var spec = user.getSpec();
        return Mono.just(spec.isEmailVerified() && StringUtils.isNotBlank(spec.getEmail()));
    }

    @Override
    public String maskedTarget(User user) {
        return maskEmail(user.getSpec().getEmail());
    }

    @Override
    public Mono<Void> sendCode(User user) {
        var username = user.getMetadata().getName();
        var email = user.getSpec().getEmail();
        return codeStore.generate(storeKey(username)).flatMap(code -> sendNotification(username, email, code));
    }

    @Override
    public Mono<Void> verify(User user, String code) {
        return codeStore.verify(storeKey(user.getMetadata().getName()), code);
    }

    Mono<Void> sendNotification(String username, String email, String code) {
        var recipient = UserIdentity.anonymousWithEmail(email);
        return notificationCenter
                .send(builder -> builder.reasonType(SUDO_EMAIL_CODE_REASON_TYPE)
                        .recipient(recipient)
                        .transactional(true)
                        .attribute("code", code)
                        .attribute("expirationAtMinutes", InMemorySudoCodeStore.CODE_TTL.toMinutes())
                        .attribute("username", username)
                        .subject(NotificationContext.Subject.builder()
                                .apiVersion(new GroupVersion(User.GROUP, User.KIND).toString())
                                .kind(User.KIND)
                                .name(recipient.name())
                                .title("安全确认验证码：" + email)
                                .build()))
                .doOnSuccess(unused -> log.info("Sent sudo email code for user '{}'", username));
    }

    static String storeKey(String username) {
        return METHOD + ":" + username;
    }

    static String maskEmail(String email) {
        if (StringUtils.isBlank(email)) {
            return null;
        }
        var at = email.indexOf('@');
        if (at <= 0) {
            return "***";
        }
        return email.charAt(0) + "***" + email.substring(at);
    }
}
