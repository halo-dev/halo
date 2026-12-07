package run.halo.app.localization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.databind.annotation.JsonSerialize;
import com.fasterxml.jackson.databind.json.JsonMapper;
import com.fasterxml.jackson.databind.ser.std.ToStringSerializer;
import java.util.List;
import java.util.Locale;
import lombok.Data;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticMessageSource;
import reactor.core.publisher.Flux;
import run.halo.app.extension.AbstractExtension;
import run.halo.app.extension.GVK;
import run.halo.app.extension.GroupVersionKind;
import run.halo.app.extension.Scheme;
import run.halo.app.extension.SchemeManager;
import run.halo.app.extension.Unstructured;
import run.halo.app.extension.event.SchemeAddedEvent;
import run.halo.app.plugin.extensionpoint.ExtensionGetter;

class DefaultResourceLocalizationDescriptorsTest {
    private final ExtensionGetter getter = mock(ExtensionGetter.class);
    private final SchemeManager schemes = mock(SchemeManager.class);
    private final JsonMapper mapper = JsonMapper.builder().build();
    private final DefaultResourceLocalizationDescriptors registry = new DefaultResourceLocalizationDescriptors(
            getter, schemes, mapper, ResourceLocalizationDescriptorLocalizer.identity());

    @Test
    void annotationOnlyExtensionUsesTheSharedDescriptorContract() {
        when(getter.getEnabledExtensions(ResourceLocalizationDescriptor.class)).thenReturn(Flux.empty());
        when(schemes.schemes()).thenReturn(List.of(Scheme.buildFromType(Article.class)));

        var descriptors = registry.getDescriptors().collectList().block();

        assertThat(descriptors).hasSize(1);
        var descriptor = descriptors.getFirst();
        assertThat(descriptor.supports()).isEqualTo(Article.GVK);
        assertThat(descriptor.titleField()).isEqualTo("title");
        assertThat(descriptor.summaryField()).isEqualTo("excerpt");
        assertThat(descriptor.fields()).extracting(LocalizableField::key).containsExactly("title", "cover", "excerpt");
        assertThat(descriptor.linkPointers()).containsExactly("/spec/permalink");
    }

    @Test
    void annotationsAndOneExplicitDescriptorAreCombined() {
        when(getter.getEnabledExtensions(ResourceLocalizationDescriptor.class))
                .thenReturn(Flux.just(new ArticleSupplement()));
        when(schemes.schemes()).thenReturn(List.of(Scheme.buildFromType(Article.class)));

        var descriptor = registry.getDescriptors().blockFirst();

        assertThat(descriptor).isNotNull();
        assertThat(descriptor.fields())
                .extracting(LocalizableField::key)
                .containsExactly("title", "cover", "excerpt", "body.html", "body.raw");
        assertThat(descriptor.fieldCollections())
                .extracting(LocalizableFieldCollection::namespace)
                .containsExactly("htmlMetas");
        assertThat(descriptor.documents())
                .extracting(LocalizableDocument::htmlField)
                .containsExactly("body.html");
        assertThat(descriptor.titleField()).isEqualTo("title");
        assertThat(descriptor.summaryField()).isEqualTo("excerpt");
        assertThat(descriptor.linkPointers()).containsExactly("/spec/permalink");
    }

    @Test
    void duplicateExplicitDescriptorsFailFast() {
        when(getter.getEnabledExtensions(ResourceLocalizationDescriptor.class))
                .thenReturn(Flux.just(new ArticleSupplement(), new ArticleSupplement()));
        when(schemes.schemes()).thenReturn(List.of(Scheme.buildFromType(Article.class)));

        assertThatThrownBy(() -> registry.getDescriptors().collectList().block())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining(Article.GVK.toString());
    }

    @Test
    void brokenDescriptorFailsFast() {
        var broken = new ResourceLocalizationDescriptor() {
            @Override
            public GroupVersionKind supports() {
                throw new IllegalStateException("broken declaration");
            }

            @Override
            public List<LocalizableField> fields() {
                return List.of();
            }
        };
        when(getter.getEnabledExtensions(ResourceLocalizationDescriptor.class))
                .thenReturn(Flux.just(broken, new ArticleSupplement()));
        when(schemes.schemes()).thenReturn(List.of(Scheme.buildFromType(Article.class)));

        assertThatThrownBy(() -> registry.getDescriptors().collectList().block())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("cannot identify its resource type");
    }

    @Test
    void conflictingSupplementFailsFast() {
        var supplemental = new ResourceLocalizationDescriptor() {
            @Override
            public GroupVersionKind supports() {
                return Article.GVK;
            }

            @Override
            public List<LocalizableField> fields() {
                return List.of(
                        LocalizableField.text("alternateTitle", "/spec/title").build());
            }
        };
        when(getter.getEnabledExtensions(ResourceLocalizationDescriptor.class)).thenReturn(Flux.just(supplemental));
        when(schemes.schemes()).thenReturn(List.of(Scheme.buildFromType(Article.class)));

        assertThatThrownBy(() -> registry.getDescriptors().collectList().block())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("conflicts with its annotation declaration");
    }

    @Test
    void explicitDocumentBindingsMustReferenceDeclaredHtmlAndRawFields() {
        var missingRaw = explicitDescriptor(
                Unrelated.GVK,
                List.of(LocalizableField.html("body.html", null).build()),
                List.of(new LocalizableDocument("body.html", "body.raw", "markdown", null)));
        var wrongHtml = explicitDescriptor(
                Unrelated.GVK,
                List.of(
                        LocalizableField.text("body.html", null).build(),
                        LocalizableField.raw("body.raw", null).build()),
                List.of(new LocalizableDocument("body.html", "body.raw", "markdown", null)));
        var wrongRaw = explicitDescriptor(
                Unrelated.GVK,
                List.of(
                        LocalizableField.html("body.html", null).build(),
                        LocalizableField.text("body.raw", null).build()),
                List.of(new LocalizableDocument("body.html", "body.raw", "markdown", null)));

        for (var descriptor : List.of(missingRaw, wrongHtml, wrongRaw)) {
            when(getter.getEnabledExtensions(ResourceLocalizationDescriptor.class))
                    .thenReturn(Flux.just(descriptor));
            when(schemes.schemes()).thenReturn(List.of(Scheme.buildFromType(Unrelated.class)));

            assertThatThrownBy(() -> registry.getDescriptors().collectList().block())
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("document");
        }
    }

    @Test
    void combinedDocumentBindingsMustReferenceDeclaredHtmlAndRawFields() {
        var supplemental = explicitDescriptor(
                Article.GVK,
                List.of(LocalizableField.html("body.html", null).build()),
                List.of(new LocalizableDocument("body.html", "body.raw", "markdown", null)));
        when(getter.getEnabledExtensions(ResourceLocalizationDescriptor.class)).thenReturn(Flux.just(supplemental));
        when(schemes.schemes()).thenReturn(List.of(Scheme.buildFromType(Article.class)));

        assertThatThrownBy(() -> registry.getDescriptors().collectList().block())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("conflicts with its annotation declaration");
    }

    @Test
    void combinedLabelsResolveThroughTheOwningMessageSource() {
        var messages = new StaticMessageSource();
        messages.addMessage("example.article.title", Locale.ENGLISH, "Articles");
        messages.addMessage("example.localization.field.title", Locale.ENGLISH, "Title");
        messages.addMessage("example.localization.field.body", Locale.ENGLISH, "Body");
        var localized = new DefaultResourceLocalizationDescriptors(
                getter,
                schemes,
                mapper,
                new DefaultResourceLocalizationDescriptorLocalizer(
                        messages, mock(run.halo.app.plugin.SpringPluginManager.class)));
        when(getter.getEnabledExtensions(ResourceLocalizationDescriptor.class))
                .thenReturn(Flux.just(new ArticleSupplement()));
        when(schemes.schemes()).thenReturn(List.of(Scheme.buildFromType(Article.class)));

        var descriptor = localized
                .getDescriptors()
                .contextWrite(context -> context.put(Locale.class, Locale.ENGLISH))
                .blockFirst();

        assertThat(descriptor).isNotNull();
        assertThat(descriptor.displayName()).isEqualTo("Articles");
        assertThat(descriptor.fields())
                .filteredOn(field -> field.key().equals("title"))
                .singleElement()
                .satisfies(field -> assertThat(field.schema().label()).isEqualTo("Title"));
        assertThat(descriptor.fields())
                .filteredOn(field -> field.key().equals("body.html"))
                .singleElement()
                .satisfies(field -> assertThat(field.schema().label()).isEqualTo("Body"));
    }

    @Test
    void unregisteringATypeRemovesItFromTheNextSubscription() {
        when(getter.getEnabledExtensions(ResourceLocalizationDescriptor.class)).thenReturn(Flux.empty());
        when(schemes.schemes()).thenReturn(List.of(Scheme.buildFromType(Article.class)), List.of());

        var result = registry.getDescriptors();

        assertThat(result.collectList().block()).hasSize(1);
        assertThat(result.collectList().block()).isEmpty();
    }

    @Test
    void unrelatedExtensionWithCustomSerializationIsNotAffected() {
        registry.onSchemeAdded(new SchemeAddedEvent(this, Scheme.buildFromType(Unrelated.class)));
        when(getter.getEnabledExtensions(ResourceLocalizationDescriptor.class)).thenReturn(Flux.empty());
        when(schemes.schemes()).thenReturn(List.of(Scheme.buildFromType(Unrelated.class)));

        assertThat(registry.getDescriptors().collectList().block()).isEmpty();
    }

    @Test
    void explicitUnannotatedSchemeDoesNotRequireAGvkAnnotation() {
        var scheme = new Scheme(
                Unstructured.class,
                new GroupVersionKind("example.com", "v1", "Explicit"),
                "explicits",
                "explicit",
                mapper.createObjectNode());
        registry.onSchemeAdded(new SchemeAddedEvent(this, scheme));
        when(getter.getEnabledExtensions(ResourceLocalizationDescriptor.class)).thenReturn(Flux.empty());
        when(schemes.schemes()).thenReturn(List.of(scheme));

        assertThat(registry.getDescriptors().collectList().block()).isEmpty();
    }

    @Test
    void malformedAnnotationsFailAtTheSchemeRegistrationBoundary() {
        var event = new SchemeAddedEvent(this, Scheme.buildFromType(Invalid.class));

        assertThatThrownBy(() -> registry.onSchemeAdded(event))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Duplicate");
    }

    @Data
    @GVK(group = "example.com", version = "v1", kind = "Article", plural = "articles", singular = "article")
    @LocalizableResource(label = "example.article.title")
    static class Article extends AbstractExtension {
        static final GroupVersionKind GVK = new GroupVersionKind("example.com", "v1", "Article");

        @LocalizableNested
        private Spec spec;

        @Data
        static class Spec {
            @LocalizableSearchTitle
            @Localizable(key = "title", label = "example.localization.field.title", required = true)
            private String title;

            @Localizable(key = "cover", type = LocalizableSchema.Type.IMAGE)
            private String cover;

            @LocalizableSearchSummary
            @Localizable(key = "excerpt", multiline = true)
            private String excerpt;

            @LocalizableLink
            private String permalink;
        }
    }

    private static final class ArticleSupplement implements ResourceLocalizationDescriptor {
        @Override
        public GroupVersionKind supports() {
            return Article.GVK;
        }

        @Override
        public List<LocalizableField> fields() {
            return List.of(
                    LocalizableField.html("body.html", null)
                            .label("example.localization.field.body")
                            .build(),
                    LocalizableField.raw("body.raw", null).build());
        }

        @Override
        public List<LocalizableFieldCollection> fieldCollections() {
            return List.of(LocalizableFieldCollection.builder("htmlMetas", "/spec/htmlMetas")
                    .valueField("content")
                    .group("SEO")
                    .entries(
                            "name",
                            entries -> entries.add(
                                    "description", LocalizableSchema.text().label("Description")))
                    .build());
        }

        @Override
        public List<LocalizableDocument> documents() {
            return List.of(new LocalizableDocument("body.html", "body.raw", "markdown", null));
        }

        @Override
        public String displayName() {
            return "example.article.title";
        }
    }

    private static ResourceLocalizationDescriptor explicitDescriptor(
            GroupVersionKind kind, List<LocalizableField> fields, List<LocalizableDocument> documents) {
        return new ResourceLocalizationDescriptor() {
            @Override
            public GroupVersionKind supports() {
                return kind;
            }

            @Override
            public List<LocalizableField> fields() {
                return fields;
            }

            @Override
            public List<LocalizableDocument> documents() {
                return documents;
            }
        };
    }

    @JsonSerialize(using = ToStringSerializer.class)
    @GVK(group = "example.com", version = "v1", kind = "Unrelated", plural = "unrelateds", singular = "unrelated")
    static class Unrelated extends AbstractExtension {
        static final GroupVersionKind GVK = new GroupVersionKind("example.com", "v1", "Unrelated");
    }

    @Data
    @GVK(group = "example.com", version = "v1", kind = "Invalid", plural = "invalids", singular = "invalid")
    static class Invalid extends AbstractExtension {
        @Localizable(key = "duplicate")
        private String first;

        @Localizable(key = "duplicate")
        private String second;
    }
}
