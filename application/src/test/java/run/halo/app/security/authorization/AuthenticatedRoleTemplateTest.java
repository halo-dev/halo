package run.halo.app.security.authorization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.mock.http.server.reactive.MockServerHttpRequest.method;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpMethod;
import run.halo.app.core.extension.Role;
import run.halo.app.extension.Unstructured;
import run.halo.app.infra.utils.YamlUnstructuredLoader;

class AuthenticatedRoleTemplateTest {

    @Test
    void shouldAllowAuthenticatedUserToLoadUIThemeBootstrap() {
        assertThat(allows(HttpMethod.GET, "/apis/uc.api.halo.run/v1alpha1/ui-themes/bootstrap"))
                .isTrue();
    }

    @Test
    void shouldNotBroadenUIThemeAccess() {
        assertThat(allows(HttpMethod.GET, "/apis/uc.api.halo.run/v1alpha1/ui-themes"))
                .isFalse();
        assertThat(allows(HttpMethod.GET, "/apis/uc.api.halo.run/v1alpha1/ui-themes/default"))
                .isFalse();
        assertThat(allows(HttpMethod.POST, "/apis/uc.api.halo.run/v1alpha1/ui-themes/bootstrap"))
                .isFalse();
    }

    @Test
    void shouldKeepUserPreferencesAccess() {
        assertThat(allows(HttpMethod.GET, "/apis/uc.api.halo.run/v1alpha1/user-preferences/dashboard"))
                .isTrue();
    }

    private static boolean allows(HttpMethod method, String path) {
        var requestInfo =
                RequestInfoFactory.INSTANCE.newRequestInfo(method(method, path).build());
        return new RbacRequestEvaluation().rulesAllow(new AttributesRecord(requestInfo), loadRules());
    }

    private static List<Role.PolicyRule> loadRules() {
        return new YamlUnstructuredLoader(new ClassPathResource("extensions/role-template-authenticated.yaml"))
                .load().stream()
                        .map(unstructured ->
                                Unstructured.OBJECT_MAPPER.convertValue(unstructured.getData(), Role.class))
                        .flatMap(role -> role.getRules().stream())
                        .toList();
    }
}
