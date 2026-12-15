package run.halo.app.theme.dialect;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticApplicationContext;
import org.thymeleaf.TemplateEngine;
import org.thymeleaf.context.Context;
import org.thymeleaf.dialect.AbstractProcessorDialect;
import org.thymeleaf.processor.IProcessor;
import org.thymeleaf.spring6.dialect.SpringStandardDialect;
import org.thymeleaf.spring6.expression.ThymeleafEvaluationContext;
import org.thymeleaf.standard.StandardDialect;
import org.thymeleaf.templateresolver.StringTemplateResolver;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import run.halo.app.localization.LocalizationContext;
import run.halo.app.localization.LocalizationScope;
import run.halo.app.theme.HaloViewResolver;

class EvaluationContextEnhancerTest {

    private TemplateEngine templateEngine;

    @BeforeEach
    void setUp() {
        var enhancerDialect = new AbstractProcessorDialect("enhancer", "halo", StandardDialect.PROCESSOR_PRECEDENCE) {
            @Override
            public Set<IProcessor> getProcessors(String dialectPrefix) {
                return Set.of(new EvaluationContextEnhancer());
            }
        };
        templateEngine = new TemplateEngine();
        templateEngine.setDialects(Set.of(enhancerDialect, new SpringStandardDialect()));
        templateEngine.addTemplateResolver(new StringTemplateResolver());
    }

    @Test
    void shouldPropagateLocalizationContextForReactivePropertyAndMethodAccess() {
        var localization = new LocalizationContext(
                Locale.SIMPLIFIED_CHINESE, Locale.ENGLISH, List.of(), LocalizationScope.PUBLIC_PAGE);
        var applicationContext = new StaticApplicationContext();
        applicationContext.refresh();
        var context = new Context();
        context.setVariable(
                ThymeleafEvaluationContext.THYMELEAF_EVALUATION_CONTEXT_CONTEXT_VARIABLE_NAME,
                new ThymeleafEvaluationContext(applicationContext, null));
        context.setVariable(
                HaloViewResolver.HaloView.CONTEXT_VIEW_KEY,
                reactor.util.context.Context.of(LocalizationContext.class, localization));
        context.setVariable("finder", new SampleFinder());

        var html = templateEngine.process("""
                <div th:text="${finder.primary}"></div>
                <span th:each="item : ${finder.items}" th:text="${item}"></span>
                <p th:text="${finder.getPrimary()}"></p>
                """, context);

        assertThat(html).contains("<div>en</div>");
        assertThat(html).contains("<span>en-1</span><span>en-2</span>");
        assertThat(html).contains("<p>en</p>");
    }

    public static class SampleFinder {

        public Mono<String> getPrimary() {
            return LocalizationContext.current()
                    .map(ctx -> ctx.targetLocale().toLanguageTag())
                    .defaultIfEmpty("source");
        }

        public Flux<String> getItems() {
            return LocalizationContext.current()
                    .map(ctx -> ctx.targetLocale().toLanguageTag())
                    .defaultIfEmpty("source")
                    .flatMapMany(tag -> Flux.just(tag + "-1", tag + "-2"));
        }
    }
}
