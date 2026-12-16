package run.halo.app.security.profile;

import java.net.URI;
import java.util.Set;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import run.halo.app.core.user.service.UserService;
import run.halo.app.infra.SystemConfigFetcher;
import run.halo.app.infra.SystemSetting;
import run.halo.app.infra.SystemSetting.IncompleteUserPolicy;

@Component
@Order(0)
public class EmailProfileCompletionRequirement implements ProfileCompletionRequirement {

    private static final ProfileCompletionStep STEP = new ProfileCompletionStep(
            URI.create("/complete-profile"), URI.create("email-not-set"), "A verified email address is required.");

    private static final Set<String> READ_ONLY_ALLOWED_PATHS = Set.of(
            "/apis/uc.api.halo.run/v1alpha1/users/-/send-email-verification-code",
            "/apis/uc.api.halo.run/v1alpha1/users/-/verify-email",
            "/apis/api.console.halo.run/v1alpha1/users/-/send-email-verification-code",
            "/apis/api.console.halo.run/v1alpha1/users/-/verify-email");

    private final SystemConfigFetcher systemConfigFetcher;

    private final UserService userService;

    private final ObjectProvider<ProfileCompletionRequirement> requirements;

    @Autowired
    EmailProfileCompletionRequirement(
            SystemConfigFetcher systemConfigFetcher,
            UserService userService,
            ObjectProvider<ProfileCompletionRequirement> requirements) {
        this.systemConfigFetcher = systemConfigFetcher;
        this.userService = userService;
        this.requirements = requirements;
    }

    EmailProfileCompletionRequirement(SystemConfigFetcher systemConfigFetcher, UserService userService) {
        this(systemConfigFetcher, userService, null);
    }

    @Override
    public Mono<ProfileCompletionStep> evaluate(String username) {
        return systemConfigFetcher
                .fetch(SystemSetting.User.GROUP, SystemSetting.User.class)
                .filterWhen(this::isVerificationEnforced)
                .flatMap(setting -> userService.getUser(username))
                .filter(user -> StringUtils.isBlank(user.getSpec().getEmail())
                        || !user.getSpec().isEmailVerified())
                .map(user -> STEP);
    }

    @Override
    public Mono<Boolean> isEnabled() {
        return systemConfigFetcher
                .fetch(SystemSetting.User.GROUP, SystemSetting.User.class)
                .map(SystemSetting.User::isMustVerifyEmailOnRegistration)
                .defaultIfEmpty(false);
    }

    @Override
    public Set<String> readOnlyAllowedPaths() {
        return READ_ONLY_ALLOWED_PATHS;
    }

    private Mono<Boolean> isVerificationEnforced(SystemSetting.User setting) {
        if (setting.isMustVerifyEmailOnRegistration()) {
            return Mono.just(true);
        }
        var policy = setting.getIncompleteUserPolicy();
        if (policy == null || policy == IncompleteUserPolicy.off) {
            return Mono.just(false);
        }
        return hasOtherEnabledRequirement().map(hasOther -> !hasOther);
    }

    private Mono<Boolean> hasOtherEnabledRequirement() {
        if (requirements == null) {
            return Mono.just(false);
        }
        return Flux.defer(() -> Flux.fromStream(requirements.orderedStream()))
                .filter(requirement -> requirement != this)
                .concatMap(ProfileCompletionRequirement::isEnabled)
                .any(Boolean::booleanValue);
    }
}
