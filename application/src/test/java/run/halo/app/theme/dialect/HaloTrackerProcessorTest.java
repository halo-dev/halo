package run.halo.app.theme.dialect;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.thymeleaf.spring6.expression.ThymeleafEvaluationContext.THYMELEAF_EVALUATION_CONTEXT_CONTEXT_VARIABLE_NAME;

import java.net.URI;
import java.util.Map;
import java.util.Set;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Attribute;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.ApplicationContext;
import org.thymeleaf.IEngineConfiguration;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import org.thymeleaf.spring6.dialect.SpringStandardDialect;
import org.thymeleaf.spring6.expression.ThymeleafEvaluationContext;
import org.thymeleaf.templateresolver.StringTemplateResolver;
import org.thymeleaf.templateresource.ITemplateResource;
import org.thymeleaf.templateresource.StringTemplateResource;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import run.halo.app.core.extension.content.Post;
import run.halo.app.core.extension.content.SinglePage;
import run.halo.app.extension.Metadata;
import run.halo.app.infra.ExternalUrlSupplier;
import run.halo.app.infra.SystemConfigFetcher;
import run.halo.app.infra.SystemSetting;
import run.halo.app.plugin.extensionpoint.ExtensionGetter;
import run.halo.app.theme.DefaultTemplateEnum;
import run.halo.app.theme.finders.vo.PostVo;
import run.halo.app.theme.finders.vo.SinglePageVo;
import run.halo.app.theme.router.ModelMapUtils;

/**
 * Integration tests for {@link HaloTrackerProcessor}.
 *
 * @see HaloTrackerProcessor
 * @see ModelMapUtils
 */
@ExtendWith(MockitoExtension.class)
class HaloTrackerProcessorTest {

    @Mock
    private ApplicationContext applicationContext;

    @Mock
    private ExtensionGetter extensionGetter;

    @Mock
    private ExternalUrlSupplier externalUrlSupplier;

    @Mock
    private SystemConfigFetcher systemConfigFetcher;

    private TemplateEngine templateEngine;

    @BeforeEach
    void setUp() {
        when(applicationContext.getBean(SystemConfigFetcher.class)).thenReturn(systemConfigFetcher);
        when(systemConfigFetcher.fetchComment()).thenReturn(Mono.just(new SystemSetting.Comment()));
        when(externalUrlSupplier.get()).thenReturn(URI.create(""));
        when(extensionGetter.getExtensions(TemplateHeadProcessor.class))
                .thenReturn(Flux.just(new HaloTrackerProcessor(externalUrlSupplier)));
        when(applicationContext.getBeanProvider(ExtensionGetter.class)).thenAnswer(invocation -> {
            @SuppressWarnings("unchecked")
            ObjectProvider<ExtensionGetter> provider = mock(ObjectProvider.class);
            when(provider.getIfUnique()).thenReturn(extensionGetter);
            return provider;
        });

        templateEngine = new TemplateEngine();
        templateEngine.setDialects(Set.of(new HaloProcessorDialect(), new SpringStandardDialect()));
        templateEngine.addTemplateResolver(new ContentTemplateResolver());
    }

    @ParameterizedTest
    @EnumSource(
            value = DefaultTemplateEnum.class,
            names = {"POST", "SINGLE_PAGE"})
    void keepsTrackerScriptCompatibleForNormalName(DefaultTemplateEnum template) {
        String result = render(template, "hello-world");

        var document = Jsoup.parse(result);
        assertThat(document.select("script")).singleElement().satisfies(script -> {
            assertThat(script.attributes().asList())
                    .extracting(Attribute::getKey)
                    .containsExactly("async", "defer", "src", "data-group", "data-plural", "data-name");
            assertThat(script.attr("src")).isEqualTo("/halo-tracker.js");
            assertThat(script.attr("data-group")).isEqualTo("content.halo.run");
            assertThat(script.attr("data-plural")).isEqualTo(pluralOf(template));
            assertThat(script.attr("data-name")).isEqualTo("hello-world");
        });
        assertThat(result).contains("""
                        <script async defer src="/halo-tracker.js" data-group="content.halo.run" data-plural="%s" data-name="hello-world"></script>""".formatted(pluralOf(template)));
    }

    @ParameterizedTest
    @EnumSource(
            value = DefaultTemplateEnum.class,
            names = {"POST", "SINGLE_PAGE"})
    void escapesMaliciousNameForContentTemplates(DefaultTemplateEnum template) {
        String maliciousName =
                "x\" onload=\"alert(1)\"></script><img src=x onerror=\"alert(1)\"><script data-injected=\"y";

        String result = render(template, maliciousName);

        var document = Jsoup.parse(result);
        assertThat(document.select("script")).singleElement().satisfies(script -> {
            assertThat(script.attributes().asList())
                    .extracting(Attribute::getKey)
                    .containsExactly("async", "defer", "src", "data-group", "data-plural", "data-name");
            assertThat(script.attr("data-name")).isEqualTo(maliciousName);
        });
        assertThat(document.select("img, [onload], [onerror], [data-injected]")).isEmpty();
        assertThat(result)
                .contains("&quot;", "&lt;/script&gt;", "&lt;img")
                .doesNotContain("\" onload=\"", "\" onerror=\"", "></script><img");
    }

    private String render(DefaultTemplateEnum template, String name) {
        var metadata = new Metadata();
        metadata.setName(name);
        Map<String, Object> model;
        if (template == DefaultTemplateEnum.POST) {
            model = ModelMapUtils.postModel(PostVo.builder()
                    .metadata(metadata)
                    .spec(new Post.PostSpec())
                    .build());
        } else {
            model = ModelMapUtils.singlePageModel(SinglePageVo.builder()
                    .metadata(metadata)
                    .spec(new SinglePage.SinglePageSpec())
                    .build());
        }
        var context = new Context();
        context.setVariables(model);
        context.setVariable(
                THYMELEAF_EVALUATION_CONTEXT_CONTEXT_VARIABLE_NAME,
                new ThymeleafEvaluationContext(applicationContext, null));
        return templateEngine.process(template.getValue(), context);
    }

    private static String pluralOf(DefaultTemplateEnum template) {
        return template == DefaultTemplateEnum.POST ? "posts" : "singlepages";
    }

    static class ContentTemplateResolver extends StringTemplateResolver {
        @Override
        protected ITemplateResource computeTemplateResource(
                IEngineConfiguration configuration,
                String ownerTemplate,
                String template,
                Map<String, Object> templateResolutionAttributes) {
            if (DefaultTemplateEnum.POST.getValue().equals(template)
                    || DefaultTemplateEnum.SINGLE_PAGE.getValue().equals(template)) {
                return new StringTemplateResource("""
                        <!DOCTYPE html>
                        <html lang="en" xmlns:th="http://www.thymeleaf.org">
                          <head>
                            <meta charset="UTF-8" />
                            <title>Content</title>
                          </head>
                          <body>
                            content
                          </body>
                        </html>
                        """);
            }
            return null;
        }
    }
}
