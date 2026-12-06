package run.halo.app.localization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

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
import run.halo.app.core.extension.content.Post;
import run.halo.app.extension.ConfigMap;
import run.halo.app.extension.Metadata;
import run.halo.app.plugin.extensionpoint.ExtensionGetter;

class DefaultResourceLocalizationServiceTest {
    ExtensionGetter getter;
    ResourceLocalizationProjector projector;
    DefaultResourceLocalizationService service;
    LocalizationContext context =
            new LocalizationContext(Locale.CHINA, Locale.US, List.of(Locale.ENGLISH), LocalizationScope.PUBLIC_PAGE);

    @BeforeEach
    void setup() {
        getter = mock(ExtensionGetter.class);
        projector = mock(ResourceLocalizationProjector.class);
        when(getter.getEnabledExtension(ResourceLocalizationProjector.class)).thenReturn(Mono.just(projector));
        service = new DefaultResourceLocalizationService(
                getter, JsonMapper.builder().findAndAddModules().build());
    }

    @Test
    void publicProjectionDelegatesToEnabledProjector() {
        var source = post("one", "源标题");
        var localized = post("one", "Title");
        when(projector.localizeAll(anyList(), eq(context))).thenReturn(Mono.just(List.of(localized)));

        assertThat(service.localize(source, context).block()).isSameAs(localized);

        verify(projector).localizeAll(List.of(source), context);
    }

    @Test
    void emptyProjectorResultRetainsTheSourceBatch() {
        var source = post("one", "源标题");
        when(projector.localizeAll(anyList(), eq(context))).thenReturn(Mono.empty());

        assertThat(service.localizeAll(List.of(source), context).block()).containsExactly(source);
    }

    @Test
    void emptySourceBatchDoesNotResolveProjector() {
        assertThat(service.localizeAll(List.of(), context).block()).isEmpty();

        verifyNoInteractions(projector);
    }

    @Test
    void explicitAndDescriptorAwareFieldsDelegateToProjector() {
        var post = post("one", "源标题");
        var subject = ResourceReference.from(post);
        var fields = LocalizableField.list(LocalizableField.text("title", "/spec/title"));
        var documents = List.of(new LocalizableDocument("content.html", "content.raw", "HTML", null));
        var sources = Map.of("title", "源标题");
        when(projector.localizeFields(subject, sources, documents, context))
                .thenReturn(Mono.just(Map.of("title", "Title")));
        when(projector.localizeFields(subject, fields, sources, documents, context))
                .thenReturn(Mono.just(Map.of("title", "Title")));

        assertThat(service.localizeFields(subject, sources, documents, context).block())
                .containsEntry("title", "Title");
        assertThat(service.localizeFields(subject, fields, sources, documents, context)
                        .block())
                .containsEntry("title", "Title");
    }

    @Test
    void descriptorAwareFieldsRejectExternalReferences() {
        var subject = ResourceReference.external("shop", "product", "42");

        StepVerifier.create(service.localizeFields(subject, Map.of("title", "Source"), context))
                .expectErrorSatisfies(error -> assertThat(error)
                        .isInstanceOf(IllegalArgumentException.class)
                        .hasMessageContaining("explicit field"));
        verifyNoInteractions(projector);
    }

    @Test
    void settingsAreCopiedBeforeDelegationAndPreserveSourceIdentity() {
        var source = settings();
        when(projector.localizeSettings(any(ConfigMap.class), eq(context))).thenAnswer(invocation -> {
            ConfigMap copy = invocation.getArgument(0);
            copy.getMetadata().setName("unexpected-name");
            copy.putDataItem("notice", "Welcome");
            return Mono.just(copy);
        });

        var projected = service.localizeSettings(source, context).block();

        assertThat(projected).isNotNull().isNotSameAs(source);
        assertThat(projected.getMetadata().getName()).isEqualTo("theme-settings");
        assertThat(projected.getData()).containsEntry("notice", "Welcome").containsEntry("color", "blue");
        assertThat(source.getData()).containsEntry("notice", "欢迎");
    }

    @Test
    void nonPublicScopesAndSourceLanguageDoNotResolveProjector() {
        var source = post("one", "源标题");
        var settings = settings();
        for (var scope : List.of(LocalizationScope.CONSOLE, LocalizationScope.INTERNAL)) {
            var internal = new LocalizationContext(Locale.CHINA, Locale.US, List.of(), scope);
            assertThat(service.localize(source, internal).block()).isSameAs(source);
            assertThat(service.localizeSettings(settings, internal).block()).isSameAs(settings);
            assertThat(service.localizeFields(ResourceReference.from(source), Map.of("title", "源标题"), internal)
                            .block())
                    .containsEntry("title", "源标题");
        }
        var sourceLanguage =
                new LocalizationContext(Locale.CHINA, Locale.CHINA, List.of(), LocalizationScope.PUBLIC_PAGE);
        assertThat(service.localize(source, sourceLanguage).block()).isSameAs(source);
        assertThat(service.localizeSettings(settings, sourceLanguage).block()).isSameAs(settings);
        verifyNoInteractions(projector);
    }

    @Test
    void missingProjectorRetainsSource() {
        when(getter.getEnabledExtension(ResourceLocalizationProjector.class)).thenReturn(Mono.empty());
        var source = post("one", "源标题");
        var settings = settings();

        assertThat(service.localize(source, context).block()).isSameAs(source);
        assertThat(service.localizeSettings(settings, context).block()).isSameAs(settings);
    }

    @Test
    void projectorFailuresRetainSource() {
        var source = post("one", "源标题");
        var settings = settings();
        when(projector.localizeAll(anyList(), eq(context)))
                .thenReturn(Mono.error(new IllegalStateException("Unavailable")));
        when(projector.localizeSettings(any(), eq(context)))
                .thenReturn(Mono.error(new IllegalStateException("Unavailable")));

        assertThat(service.localize(source, context).block()).isSameAs(source);
        assertThat(service.localizeSettings(settings, context).block()).isSameAs(settings);
    }

    @Test
    void descriptorFailuresAreNotSwallowed() {
        var source = post("one", "源标题");
        when(projector.localizeAll(anyList(), eq(context)))
                .thenReturn(Mono.error(new ResourceLocalizationDescriptorException("Invalid descriptor")));

        assertThatThrownBy(() -> service.localize(source, context).block())
                .isInstanceOf(ResourceLocalizationDescriptorException.class)
                .hasMessageContaining("Invalid descriptor");
    }

    @Test
    void slowProjectorHasABoundedFallback() {
        var source = post("one", "源标题");
        when(projector.localizeAll(anyList(), eq(context))).thenReturn(Mono.never());

        StepVerifier.withVirtualTime(() -> service.localize(source, context))
                .thenAwait(Duration.ofSeconds(3))
                .expectNext(source)
                .verifyComplete();
    }

    private static Post post(String name, String title) {
        var post = new Post();
        var metadata = new Metadata();
        metadata.setName(name);
        post.setMetadata(metadata);
        var spec = new Post.PostSpec();
        spec.setTitle(title);
        spec.setSlug("unchanged-slug");
        post.setSpec(spec);
        post.getStatusOrDefault().setExcerpt("源摘要");
        return post;
    }

    private static ConfigMap settings() {
        var source = new ConfigMap();
        var metadata = new Metadata();
        metadata.setName("theme-settings");
        source.setMetadata(metadata);
        source.setData(new LinkedHashMap<>(Map.of("notice", "欢迎", "color", "blue")));
        return source;
    }
}
