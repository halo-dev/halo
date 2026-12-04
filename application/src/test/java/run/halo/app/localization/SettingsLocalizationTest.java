package run.halo.app.localization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.json.JsonMapper;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import run.halo.app.extension.ConfigMap;
import run.halo.app.extension.Metadata;
import run.halo.app.plugin.extensionpoint.ExtensionGetter;

class SettingsLocalizationTest {
    private final ExtensionGetter getter = mock(ExtensionGetter.class);
    private final ResourceLocalizationProjector projector = mock(ResourceLocalizationProjector.class);
    private final DefaultResourceLocalizationService service = new DefaultResourceLocalizationService(
            getter, JsonMapper.builder().findAndAddModules().build());

    @BeforeEach
    void setup() {
        when(getter.getEnabledExtension(ResourceLocalizationProjector.class)).thenReturn(Mono.just(projector));
    }

    @Test
    void isolatesInputAndOutputAndPreservesTheOriginalIdentity() {
        var source = source();
        when(projector.localizeSettings(any(), any())).thenAnswer(invocation -> {
            ConfigMap copy = invocation.getArgument(0);
            copy.getMetadata().setName("unexpected-name");
            copy.getData().put("notice", "Welcome");
            return Mono.just(copy);
        });

        var projected = service.localizeSettings(source, context(LocalizationScope.PUBLIC_PAGE))
                .block();

        assertThat(projected).isNotNull().isNotSameAs(source);
        assertThat(projected.getMetadata().getName()).isEqualTo("theme-settings");
        assertThat(projected.getData()).containsEntry("notice", "Welcome").containsEntry("color", "blue");
        projected.getData().put("color", "red");
        assertThat(source.getMetadata().getName()).isEqualTo("theme-settings");
        assertThat(source.getData()).containsEntry("notice", "欢迎").containsEntry("color", "blue");
    }

    @Test
    void onlyPublicRequestsCanProjectSettings() {
        var source = source();
        for (var scope :
                List.of(LocalizationScope.CONSOLE, LocalizationScope.INTERNAL, LocalizationScope.SEARCH_INDEX)) {
            assertThat(service.localizeSettings(source, context(scope)).block()).isSameAs(source);
        }
        var sourceLanguage =
                new LocalizationContext(Locale.CHINA, Locale.CHINA, List.of(), LocalizationScope.PUBLIC_PAGE);
        assertThat(service.localizeSettings(source, sourceLanguage).block()).isSameAs(source);
        verifyNoInteractions(projector);
    }

    @Test
    void publicApiUsesTheSameProjection() {
        var source = source();
        when(projector.localizeSettings(any(), any())).thenAnswer(invocation -> {
            ConfigMap copy = invocation.getArgument(0);
            copy.putDataItem("notice", "Welcome");
            return Mono.just(copy);
        });
        assertThat(service.localizeSettings(source, context(LocalizationScope.PUBLIC_API))
                        .block()
                        .getData())
                .containsEntry("notice", "Welcome");
    }

    @Test
    void missingProjectorAndEmptyResultsKeepTheSource() {
        var source = source();
        when(getter.getEnabledExtension(ResourceLocalizationProjector.class)).thenReturn(Mono.empty());
        assertThat(service.localizeSettings(source, context(LocalizationScope.PUBLIC_PAGE))
                        .block())
                .isSameAs(source);

        when(getter.getEnabledExtension(ResourceLocalizationProjector.class)).thenReturn(Mono.just(projector));
        when(projector.localizeSettings(any(), eq(context(LocalizationScope.PUBLIC_PAGE))))
                .thenReturn(Mono.empty());
        assertThat(service.localizeSettings(source, context(LocalizationScope.PUBLIC_PAGE))
                        .block())
                .isSameAs(source);
    }

    @Test
    void projectorFailureCannotChangeTheOriginalOrBreakThePage() {
        var source = source();
        when(projector.localizeSettings(any(), any())).thenAnswer(invocation -> {
            ConfigMap copy = invocation.getArgument(0);
            copy.getData().clear();
            throw new IllegalStateException("Unavailable");
        });
        assertThat(service.localizeSettings(source, context(LocalizationScope.PUBLIC_PAGE))
                        .block())
                .isSameAs(source);
        assertThat(source.getData()).containsEntry("notice", "欢迎");
    }

    @Test
    void slowProjectorHasABoundedFallback() {
        var source = source();
        when(projector.localizeSettings(any(), any())).thenReturn(Mono.never());
        StepVerifier.withVirtualTime(() -> service.localizeSettings(source, context(LocalizationScope.PUBLIC_PAGE)))
                .thenAwait(Duration.ofSeconds(3))
                .expectNext(source)
                .verifyComplete();
    }

    private static LocalizationContext context(LocalizationScope scope) {
        return new LocalizationContext(Locale.CHINA, Locale.ENGLISH, List.of(), scope);
    }

    private static ConfigMap source() {
        var source = new ConfigMap();
        var metadata = new Metadata();
        metadata.setName("theme-settings");
        source.setMetadata(metadata);
        source.setData(new LinkedHashMap<>(Map.of("notice", "欢迎", "color", "blue")));
        return source;
    }
}
