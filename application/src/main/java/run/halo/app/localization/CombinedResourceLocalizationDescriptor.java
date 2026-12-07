package run.halo.app.localization;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;
import reactor.core.publisher.Mono;
import run.halo.app.extension.Extension;
import run.halo.app.extension.GroupVersionKind;

/**
 * Combines annotations with a resource owner's supplemental declaration.
 *
 * @since 2.28.0
 */
final class CombinedResourceLocalizationDescriptor implements ResourceLocalizationDescriptor {
    private final ResourceLocalizationDescriptor declarations;
    private final ResourceLocalizationDescriptor supplemental;
    private final List<LocalizableField> fields;
    private final List<LocalizableFieldCollection> fieldCollections;
    private final List<LocalizableDocument> documents;
    private final List<String> linkPointers;

    private CombinedResourceLocalizationDescriptor(
            ResourceLocalizationDescriptor declarations, ResourceLocalizationDescriptor supplemental) {
        this.declarations = declarations;
        this.supplemental = supplemental;
        fields = combine(declarations.fields(), supplemental.fields());
        fieldCollections = combine(declarations.fieldCollections(), supplemental.fieldCollections());
        documents = combine(declarations.documents(), supplemental.documents());
        linkPointers = combine(declarations.linkPointers(), supplemental.linkPointers()).stream()
                .distinct()
                .toList();
    }

    static Optional<ResourceLocalizationDescriptor> combine(
            ResourceLocalizationDescriptor declarations, ResourceLocalizationDescriptor supplemental) {
        if (!compatible(declarations, supplemental)) {
            return Optional.empty();
        }
        return Optional.of(new CombinedResourceLocalizationDescriptor(declarations, supplemental));
    }

    static boolean compatible(
            ResourceLocalizationDescriptor declarations, ResourceLocalizationDescriptor supplemental) {
        var fields = combine(declarations.fields(), supplemental.fields());
        if (!uniqueFields(fields)) {
            return false;
        }
        if (!uniqueNamespaces(combine(declarations.fieldCollections(), supplemental.fieldCollections()))) {
            return false;
        }
        var documents = combine(declarations.documents(), supplemental.documents());
        if (!uniqueDocuments(documents)) {
            return false;
        }
        if (!validDocuments(documents, fields)) {
            return false;
        }
        var links = combine(declarations.linkPointers(), supplemental.linkPointers());
        return uniqueLinks(links, fields);
    }

    static void validate(ResourceLocalizationDescriptor descriptor, GroupVersionKind kind) {
        if (!uniqueFields(descriptor.fields())) {
            throw new ResourceLocalizationDescriptorException(
                    "Localization descriptor for " + kind + " declares duplicate or overlapping fields");
        }
        if (!uniqueNamespaces(descriptor.fieldCollections())) {
            throw new ResourceLocalizationDescriptorException(
                    "Localization descriptor for " + kind + " declares duplicate field collection namespaces");
        }
        if (!uniqueDocuments(descriptor.documents())) {
            throw new ResourceLocalizationDescriptorException(
                    "Localization descriptor for " + kind + " declares duplicate document fields");
        }
        if (!validDocuments(descriptor.documents(), descriptor.fields())) {
            throw new ResourceLocalizationDescriptorException("Localization descriptor for " + kind
                    + " declares document fields that are not declared as HTML or RAW_CONTENT");
        }
        if (!uniqueLinks(descriptor.linkPointers(), descriptor.fields())) {
            throw new ResourceLocalizationDescriptorException(
                    "Localization descriptor for " + kind + " declares invalid or overlapping link pointers");
        }
    }

    private static boolean uniqueFields(List<LocalizableField> fields) {
        var keys = new HashSet<String>();
        if (fields.stream().map(LocalizableField::key).anyMatch(key -> !keys.add(key))) {
            return false;
        }
        for (int index = 0; index < fields.size(); index++) {
            for (int otherIndex = index + 1; otherIndex < fields.size(); otherIndex++) {
                if (pointersOverlap(
                        fields.get(index).pointer(), fields.get(otherIndex).pointer())) {
                    return false;
                }
            }
        }
        return true;
    }

    private static boolean pointersOverlap(String left, String right) {
        if (left == null || right == null) {
            return false;
        }
        return left.equals(right) || left.startsWith(right + "/") || right.startsWith(left + "/");
    }

    private static boolean uniqueNamespaces(List<LocalizableFieldCollection> collections) {
        var namespaces = new HashSet<String>();
        return collections.stream().map(LocalizableFieldCollection::namespace).allMatch(namespaces::add);
    }

    private static boolean uniqueDocuments(List<LocalizableDocument> documents) {
        var keys = new HashSet<String>();
        for (var document : documents) {
            if (!keys.add(document.htmlField())) {
                return false;
            }
            if (document.rawField() != null && !keys.add(document.rawField())) {
                return false;
            }
        }
        return true;
    }

    private static boolean validDocuments(List<LocalizableDocument> documents, List<LocalizableField> fields) {
        var formats = new HashMap<String, LocalizableField.Format>();
        for (var field : fields) {
            formats.put(field.key(), field.format());
        }
        for (var document : documents) {
            if (formats.get(document.htmlField()) != LocalizableField.Format.HTML) {
                return false;
            }
            if (document.rawField() != null
                    && formats.get(document.rawField()) != LocalizableField.Format.RAW_CONTENT) {
                return false;
            }
        }
        return true;
    }

    private static boolean uniqueLinks(List<String> links, List<LocalizableField> fields) {
        for (var pointer : links.stream().distinct().toList()) {
            if (pointer == null || pointer.isEmpty() || !pointer.startsWith("/")) {
                return false;
            }
            for (var field : fields) {
                if (pointersOverlap(field.pointer(), pointer)) {
                    return false;
                }
            }
        }
        return true;
    }

    private static <T> List<T> combine(List<T> declarations, List<T> supplemental) {
        return Stream.concat(declarations.stream(), supplemental.stream()).toList();
    }

    @Override
    public GroupVersionKind supports() {
        return supplemental.supports();
    }

    @Override
    public List<LocalizableField> fields() {
        return fields;
    }

    @Override
    public List<LocalizableFieldCollection> fieldCollections() {
        return fieldCollections;
    }

    @Override
    public List<LocalizableField> resolveDisplayFields(JsonNode source) {
        var resolved = new ArrayList<LocalizableField>();
        resolved.addAll(declarations.resolveDisplayFields(source));
        resolved.addAll(supplemental.resolveDisplayFields(source));
        return LocalizableFieldResolver.resolveCombined(resolved);
    }

    @Override
    public List<LocalizableDocument> documents() {
        return documents;
    }

    @Override
    public List<String> linkPointers() {
        return linkPointers;
    }

    @Override
    public Mono<List<LocalizableDocument>> resolveDocuments(Extension resource) {
        return supplemental.resolveDocuments(resource);
    }

    @Override
    public Mono<Map<String, String>> resolveFields(Extension resource, Map<String, String> extracted) {
        return supplemental.resolveFields(resource, extracted);
    }

    @Override
    public String displayName() {
        var displayName = supplemental.displayName();
        if (Objects.equals(displayName, supplemental.supports().kind())) {
            return declarations.displayName();
        }
        return displayName;
    }

    @Override
    public String titleField() {
        var title = supplemental.titleField();
        return title == null ? declarations.titleField() : title;
    }

    @Override
    public String summaryField() {
        var summary = supplemental.summaryField();
        return summary == null ? declarations.summaryField() : summary;
    }

    @Override
    public boolean isEligible(Extension resource) {
        return supplemental.isEligible(resource);
    }

    @Override
    public boolean publiclyVisible(Extension resource) {
        return supplemental.publiclyVisible(resource);
    }

    @Override
    public boolean indexable(Extension resource) {
        return supplemental.indexable(resource);
    }

    @Override
    public String permalink(Extension resource) {
        return supplemental.permalink(resource);
    }

    @Override
    public String revision(Extension resource) {
        return supplemental.revision(resource);
    }

    @Override
    public Instant updatedAt(Extension resource) {
        return supplemental.updatedAt(resource);
    }
}
