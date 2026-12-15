package run.halo.app.infra.config;

import static org.assertj.core.api.Assertions.assertThat;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.Operation;
import io.swagger.v3.oas.models.PathItem;
import io.swagger.v3.oas.models.Paths;
import io.swagger.v3.oas.models.parameters.Parameter;
import org.junit.jupiter.api.Test;
import run.halo.app.localization.PublicApiLocalizationWebFilter;
import run.halo.app.theme.ThemeLocaleContextResolver;

class SwaggerConfigTest {

    @Test
    void addsOptionalLanguageQueryParameterOnlyToPublicReadsAndPublicSearch() {
        var openApi = new OpenAPI().components(new Components()).paths(new Paths());
        openApi.getPaths()
                .addPathItem(
                        "/apis/api.content.halo.run/v1alpha1/posts",
                        new PathItem()
                                .get(new Operation())
                                .head(new Operation())
                                .post(new Operation()));
        openApi.getPaths()
                .addPathItem(PublicApiLocalizationWebFilter.PUBLIC_SEARCH_PATH, new PathItem().post(new Operation()));
        openApi.getPaths()
                .addPathItem("/apis/api.console.halo.run/v1alpha1/posts", new PathItem().get(new Operation()));
        openApi.getPaths().addPathItem("/apis/content.halo.run/v1alpha1/posts", new PathItem().get(new Operation()));

        new SwaggerConfig().openApiCustomizer().customise(openApi);

        var publicPosts = openApi.getPaths().get("/apis/api.content.halo.run/v1alpha1/posts");
        assertHasLanguageQueryParam(publicPosts.getGet());
        assertHasLanguageQueryParam(publicPosts.getHead());
        assertThat(publicPosts.getPost().getParameters()).isNullOrEmpty();

        var publicSearch = openApi.getPaths().get(PublicApiLocalizationWebFilter.PUBLIC_SEARCH_PATH);
        assertHasLanguageQueryParam(publicSearch.getPost());

        assertThat(openApi.getPaths()
                        .get("/apis/api.console.halo.run/v1alpha1/posts")
                        .getGet()
                        .getParameters())
                .isNullOrEmpty();
        assertThat(openApi.getPaths()
                        .get("/apis/content.halo.run/v1alpha1/posts")
                        .getGet()
                        .getParameters())
                .isNullOrEmpty();
    }

    private static void assertHasLanguageQueryParam(Operation operation) {
        assertThat(operation.getParameters())
                .isNotNull()
                .extracting(Parameter::getName)
                .containsExactly(ThemeLocaleContextResolver.LANGUAGE_PARAMETER_NAME);
        assertThat(operation.getParameters().getFirst().getIn()).isEqualTo("query");
        assertThat(operation.getParameters().getFirst().getRequired()).isFalse();
    }
}
