package run.halo.app.security.preauth;

import static org.springframework.http.MediaType.APPLICATION_FORM_URLENCODED;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.web.reactive.function.server.RequestPredicates.contentType;
import static org.springframework.web.reactive.function.server.RequestPredicates.path;
import static run.halo.app.infra.ValidationUtils.validate;

import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import io.github.resilience4j.ratelimiter.RequestNotPermitted;
import io.github.resilience4j.reactor.ratelimiter.operator.RateLimiterOperator;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import java.util.Locale;
import lombok.RequiredArgsConstructor;
import org.apache.commons.lang3.StringUtils;
import org.springframework.context.annotation.Bean;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.stereotype.Component;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.Validator;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerRequest;
import org.springframework.web.reactive.function.server.ServerResponse;
import org.springframework.web.server.ServerWebInputException;
import reactor.core.publisher.Mono;
import run.halo.app.core.extension.User;
import run.halo.app.core.user.service.EmailVerificationService;
import run.halo.app.core.user.service.UserService;
import run.halo.app.extension.MetadataUtil;
import run.halo.app.extension.ReactiveExtensionClient;
import run.halo.app.infra.SystemConfigFetcher;
import run.halo.app.infra.SystemSetting;
import run.halo.app.infra.SystemSetting.IncompleteUserPolicy;
import run.halo.app.infra.exception.EmailAlreadyTakenException;
import run.halo.app.infra.exception.EmailVerificationFailed;
import run.halo.app.infra.exception.RateLimitExceededException;
import run.halo.app.infra.exception.RequestBodyValidationException;
import run.halo.app.infra.utils.HaloUtils;
import run.halo.app.security.profile.EmailProfileCompletionRequirement;
import run.halo.app.security.profile.ProfileCompletionFlow;

@Component
@RequiredArgsConstructor
class EmailProfileCompletionEndpoint {

    private static final String EMAIL_FIELD = "email";
    private static final String EMAIL_CODE_FIELD = "emailCode";

    private final UserService userService;

    private final SystemConfigFetcher systemConfigFetcher;

    private final EmailVerificationService emailVerificationService;

    private final RateLimiterRegistry rateLimiterRegistry;

    private final ReactiveExtensionClient client;

    private final ProfileCompletionFlow profileCompletionFlow;

    private final Validator validator;

    @Bean
    @Order(Ordered.HIGHEST_PRECEDENCE + 100)
    RouterFunction<ServerResponse> completeProfileEndpoints() {
        return RouterFunctions.nest(
                path("/complete-profile"),
                RouterFunctions.route()
                        .GET("", this::renderPage)
                        .POST("/send-email-code", contentType(APPLICATION_JSON), this::sendEmailCode)
                        .POST("", contentType(APPLICATION_FORM_URLENCODED), this::completeProfile)
                        .before(HaloUtils.noCache())
                        .build());
    }

    private Mono<ServerResponse> renderPage(ServerRequest request) {
        return currentProfile().flatMap(profile -> {
            if (hasVerifiedEmail(profile.user())) {
                return redirectToNextStep(request, profile.username());
            }
            var form = new CompleteProfileForm(profile.user().getSpec().getEmail(), null);
            return renderForm(profile, form);
        });
    }

    private Mono<ServerResponse> sendEmailCode(ServerRequest request) {
        return currentProfile().flatMap(profile -> {
            if (hasVerifiedEmail(profile.user())) {
                return redirectToNextStep(request, profile.username());
            }
            return request.bodyToMono(SendEmailCodeBody.class)
                    .switchIfEmpty(Mono.error(() -> new ServerWebInputException("Request body is required.")))
                    .flatMap(body -> {
                        var bindingResult = validate(body, "body", validator, request.exchange());
                        if (bindingResult.hasErrors()) {
                            return Mono.error(new RequestBodyValidationException(bindingResult));
                        }
                        var email = normalizeEmail(body.email());
                        return userService.checkEmailAlreadyVerified(email).flatMap(emailTaken -> {
                            if (emailTaken) {
                                return Mono.error(new EmailAlreadyTakenException("Email already taken."));
                            }
                            return Mono.just(profile.username())
                                    .transformDeferred(sendEmailVerificationCodeRateLimiter(profile.username()))
                                    .flatMap(ignored ->
                                            emailVerificationService.sendVerificationCode(profile.username(), email))
                                    .onErrorMap(RequestNotPermitted.class, RateLimitExceededException::new);
                        });
                    })
                    .then(ServerResponse.accepted().build());
        });
    }

    private Mono<ServerResponse> completeProfile(ServerRequest request) {
        return currentProfile().flatMap(profile -> {
            if (hasVerifiedEmail(profile.user())) {
                return redirectToNextStep(request, profile.username());
            }
            return request.formData().flatMap(formData -> {
                var form = new CompleteProfileForm(formData.getFirst(EMAIL_FIELD), formData.getFirst(EMAIL_CODE_FIELD));
                var bindingResult = validate(form, "form", validator, request.exchange());
                if (bindingResult.hasFieldErrors(EMAIL_FIELD)) {
                    return renderFormError(
                            profile, form, EMAIL_FIELD, "form.error.emailInvalid", "Enter a valid email address.");
                }
                var email = normalizeEmail(form.email());
                return userService.checkEmailAlreadyVerified(email).flatMap(emailTaken -> {
                    if (emailTaken) {
                        return renderFormError(
                                profile,
                                form,
                                EMAIL_FIELD,
                                "form.error.emailTaken",
                                "This email address is already used by another user.");
                    }
                    return verifyOrSave(request, profile, form, email);
                });
            });
        });
    }

    private Mono<ServerResponse> verifyOrSave(
            ServerRequest request, CurrentProfile profile, CompleteProfileForm form, String email) {
        var code = form.emailCode();
        if (profile.verificationRequired() && StringUtils.isBlank(code)) {
            return renderFormError(
                    profile, form, EMAIL_CODE_FIELD, "form.error.codeRequired", "Enter the email verification code.");
        }
        if (StringUtils.isNotBlank(code)) {
            return verifyEmail(request, profile, form, email, code);
        }
        profile.user().getSpec().setEmail(email);
        profile.user().getSpec().setEmailVerified(false);
        return client.update(profile.user()).then(redirectToNextStep(request, profile.username()));
    }

    private Mono<ServerResponse> verifyEmail(
            ServerRequest request, CurrentProfile profile, CompleteProfileForm form, String email, String code) {
        var emailToVerify = MetadataUtil.nullSafeAnnotations(profile.user()).get(User.EMAIL_TO_VERIFY);
        if (!StringUtils.equalsIgnoreCase(emailToVerify, email)) {
            return renderFormError(
                    profile,
                    form,
                    EMAIL_FIELD,
                    "form.error.emailChanged",
                    "The email address changed. Send a new verification code.");
        }
        return Mono.just(profile.username())
                .transformDeferred(verificationEmailRateLimiter(profile.username()))
                .flatMap(ignored -> emailVerificationService.verify(profile.username(), code))
                .onErrorMap(RequestNotPermitted.class, RateLimitExceededException::new)
                .then(redirectToNextStep(request, profile.username()))
                .onErrorResume(
                        EmailVerificationFailed.class,
                        error -> renderFormError(
                                profile,
                                form,
                                EMAIL_CODE_FIELD,
                                "form.error.codeInvalid",
                                "The verification code is invalid or expired."))
                .onErrorResume(
                        RateLimitExceededException.class,
                        error -> renderFormError(
                                profile,
                                form,
                                EMAIL_CODE_FIELD,
                                "form.error.rateLimitExceeded",
                                "Too many attempts. Try again later."));
    }

    private Mono<CurrentProfile> currentProfile() {
        return ReactiveSecurityContextHolder.getContext()
                .map(SecurityContext::getAuthentication)
                .map(authentication -> authentication.getName())
                .flatMap(username -> Mono.zip(
                                userService.getUser(username),
                                systemConfigFetcher.fetch(SystemSetting.User.GROUP, SystemSetting.User.class))
                        .flatMap(tuple -> isVerificationRequired(tuple.getT2())
                                .map(verificationRequired ->
                                        new CurrentProfile(username, tuple.getT1(), verificationRequired))));
    }

    private Mono<Boolean> isVerificationRequired(SystemSetting.User setting) {
        if (setting.isMustVerifyEmailOnRegistration()) {
            return Mono.just(true);
        }
        var policy = setting.getIncompleteUserPolicy();
        if (policy == null || policy == IncompleteUserPolicy.off) {
            return Mono.just(false);
        }
        return profileCompletionFlow
                .hasEnabledRequirementExcluding(EmailProfileCompletionRequirement.class)
                .map(hasOther -> !hasOther);
    }

    private Mono<ServerResponse> renderForm(CurrentProfile profile, CompleteProfileForm form) {
        var bindingResult = new BeanPropertyBindingResult(form, "form");
        var model = bindingResult.getModel();
        model.put("emailVerificationRequired", profile.verificationRequired());
        return ServerResponse.ok().render("complete_profile", model);
    }

    private Mono<ServerResponse> renderFormError(
            CurrentProfile profile, CompleteProfileForm form, String field, String code, String defaultMessage) {
        var bindingResult = new BeanPropertyBindingResult(form, "form");
        bindingResult.rejectValue(field, code, defaultMessage);
        var model = bindingResult.getModel();
        model.put("emailVerificationRequired", profile.verificationRequired());
        return ServerResponse.ok().render("complete_profile", model);
    }

    private Mono<ServerResponse> redirectToNextStep(ServerRequest request, String username) {
        return profileCompletionFlow
                .getRedirectUri(username, request.exchange())
                .flatMap(uri ->
                        ServerResponse.status(HttpStatus.FOUND).location(uri).build());
    }

    private <T> RateLimiterOperator<T> sendEmailVerificationCodeRateLimiter(String username) {
        var rateLimiter = rateLimiterRegistry.rateLimiter(
                "send-email-verification-code-" + username, "send-email-verification-code");
        return RateLimiterOperator.of(rateLimiter);
    }

    private <T> RateLimiterOperator<T> verificationEmailRateLimiter(String username) {
        var rateLimiter = rateLimiterRegistry.rateLimiter("verify-email-" + username, "verify-email");
        return RateLimiterOperator.of(rateLimiter);
    }

    private static String normalizeEmail(String email) {
        return email.toLowerCase(Locale.ROOT);
    }

    private static boolean hasVerifiedEmail(User user) {
        return StringUtils.isNotBlank(user.getSpec().getEmail())
                && user.getSpec().isEmailVerified();
    }

    record SendEmailCodeBody(@Email @NotBlank String email) {}

    record CompleteProfileForm(@Email @NotBlank String email, String emailCode) {}

    private record CurrentProfile(String username, User user, boolean verificationRequired) {}
}
