package run.halo.app.core.extension;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import run.halo.app.extension.Unstructured;
import run.halo.app.infra.utils.YamlUnstructuredLoader;

class RoleTemplateMetadataTest {

    @Test
    void shouldExposeStandardDescriptionAnnotationConstant() {
        assertThat(Role.DESCRIPTION_ANNO).isEqualTo("rbac.authorization.halo.run/description");
    }

    @Test
    void shouldProvideDescriptionForAllVisibleBuiltInRoleTemplates() throws IOException {
        var resolver = new PathMatchingResourcePatternResolver();
        var resources = resolver.getResources("classpath*:extensions/role-template-*.yaml");

        List<Role> visibleRoleTemplates = Arrays.stream(resources)
                .flatMap(resource -> new YamlUnstructuredLoader(resource).load().stream())
                .map(unstructured -> Unstructured.OBJECT_MAPPER.convertValue(unstructured.getData(), Role.class))
                .filter(role -> role.getMetadata() != null)
                .filter(role -> role.getMetadata().getDeletionTimestamp() == null)
                .filter(role -> role.getMetadata().getLabels() != null)
                .filter(role -> Boolean.TRUE
                        .toString()
                        .equals(role.getMetadata().getLabels().get(Role.TEMPLATE_LABEL_NAME)))
                .filter(role -> !Boolean.TRUE
                        .toString()
                        .equals(role.getMetadata().getLabels().get(Role.HIDDEN_LABEL_NAME)))
                .toList();

        assertThat(visibleRoleTemplates).isNotEmpty();
        assertThat(visibleRoleTemplates).allSatisfy(role -> {
            assertThat(role.getMetadata().getAnnotations())
                    .as("RoleTemplate %s annotations", role.getMetadata().getName())
                    .isNotNull()
                    .containsKey(Role.DESCRIPTION_ANNO);
            assertThat(role.getMetadata().getAnnotations().get(Role.DESCRIPTION_ANNO))
                    .as("RoleTemplate %s description", role.getMetadata().getName())
                    .isNotBlank();
        });
    }
}
