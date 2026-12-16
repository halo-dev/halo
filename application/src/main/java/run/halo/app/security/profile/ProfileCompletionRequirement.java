package run.halo.app.security.profile;

import java.util.Optional;
import java.util.Set;
import org.springframework.security.web.server.util.matcher.ServerWebExchangeMatcher;
import reactor.core.publisher.Mono;

/** Determines whether a user has a pending profile-completion step. */
public interface ProfileCompletionRequirement {

    /**
     * Evaluates the requirement for the current user.
     *
     * <p>Requirements are evaluated in Spring order and the first returned step wins.
     */
    Mono<ProfileCompletionStep> evaluate(String username);

    /**
     * Reports whether this requirement is explicitly configured as enabled.
     *
     * <p>Used to decide whether fallback requirements should activate when an incomplete-user policy is configured
     * without an explicit verification switch.
     */
    default Mono<Boolean> isEnabled() {
        return Mono.just(false);
    }

    /** Optional request matcher for endpoints that must remain accessible while completing this requirement. */
    default Optional<ServerWebExchangeMatcher> exemptMatcher() {
        return Optional.empty();
    }

    /**
     * Paths that remain allowed for write requests under a {@code readonly} incomplete-user policy so users can
     * complete verification.
     */
    default Set<String> readOnlyAllowedPaths() {
        return Set.of();
    }
}
