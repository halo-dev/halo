package run.halo.app.localization;

import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.util.context.ContextView;
import run.halo.app.extension.GroupVersionKind;
import run.halo.app.extension.SchemeManager;
import run.halo.app.extension.event.SchemeAddedEvent;
import run.halo.app.plugin.event.HaloPluginStartedEvent;
import run.halo.app.plugin.extensionpoint.ExtensionGetter;

/**
 * Resolves enabled explicit descriptors and annotation declarations from currently registered Extension schemes.
 * Annotation declarations form the base contract; one explicit descriptor supplies complex fields, collections and
 * document behavior. Only annotation compilation is cached, using class-owned entries which do not prevent plugin
 * classloader disposal.
 *
 * @since 2.28.0
 */
@Component
public class DefaultResourceLocalizationDescriptors implements ResourceLocalizationDescriptors {
    private final ExtensionGetter extensionGetter;
    private final SchemeManager schemes;
    private final LocalizableAnnotations annotations;
    private final ResourceLocalizationDescriptorLocalizer localizer;

    @Autowired
    public DefaultResourceLocalizationDescriptors(
            ExtensionGetter extensionGetter,
            SchemeManager schemes,
            ObjectMapper mapper,
            ResourceLocalizationDescriptorLocalizer localizer) {
        this.extensionGetter = Objects.requireNonNull(extensionGetter);
        this.schemes = Objects.requireNonNull(schemes);
        this.annotations = new LocalizableAnnotations(Objects.requireNonNull(mapper));
        this.localizer = Objects.requireNonNull(localizer);
    }

    /** Fails scheme registration before an invalid annotation declaration can become publicly readable. */
    @EventListener
    public void onSchemeAdded(SchemeAddedEvent event) {
        var type = event.getScheme().type();
        if (annotations.fields(type).isEmpty()) {
            return;
        }
        annotations.descriptor(type);
    }

    @EventListener(ApplicationReadyEvent.class)
    public void validateOnStartup() {
        validateDescriptors("Startup localization descriptor validation failed");
    }

    @EventListener
    public void onPluginStarted(HaloPluginStartedEvent event) {
        validateDescriptors("Localization descriptor validation failed after plugin "
                + event.getPlugin().getPluginId());
    }

    private void validateDescriptors(String message) {
        try {
            getDescriptors().collectList().block(Duration.ofSeconds(5));
        } catch (RuntimeException error) {
            throw new IllegalStateException(message, error);
        }
    }

    @Override
    public Flux<ResourceLocalizationDescriptor> getDescriptors() {
        return Flux.deferContextual(context -> descriptors(locale(context)));
    }

    private Flux<ResourceLocalizationDescriptor> descriptors(Locale locale) {
        return extensionGetter
                .getEnabledExtensions(ResourceLocalizationDescriptor.class)
                .filter(Objects::nonNull)
                .collectList()
                .flatMapMany(explicit -> mergeDescriptors(explicit, locale));
    }

    private Flux<ResourceLocalizationDescriptor> mergeDescriptors(
            List<ResourceLocalizationDescriptor> explicit, Locale locale) {
        var declarations = annotationDescriptors(locale);
        var explicitByKind = explicitByKind(explicit);
        var result = new ArrayList<ResourceLocalizationDescriptor>();
        explicitByKind.forEach((kind, descriptors) -> {
            var resolved = new ArrayList<ResourceLocalizationDescriptor>();
            addExplicit(resolved, declarations.get(kind), descriptors, locale);
            result.addAll(resolved);
        });
        declarations.forEach((kind, descriptor) -> {
            if (!explicitByKind.containsKey(kind)) {
                result.add(descriptor);
            }
        });
        return Flux.fromIterable(result);
    }

    private static Map<GroupVersionKind, List<ResourceLocalizationDescriptor>> explicitByKind(
            List<ResourceLocalizationDescriptor> explicit) {
        var result = new LinkedHashMap<GroupVersionKind, List<ResourceLocalizationDescriptor>>();
        for (var descriptor : explicit) {
            var kind = resolveKind(descriptor);
            if (kind != null) {
                result.computeIfAbsent(kind, ignored -> new ArrayList<>()).add(descriptor);
            }
        }
        return result;
    }

    private static GroupVersionKind resolveKind(ResourceLocalizationDescriptor descriptor) {
        GroupVersionKind kind;
        try {
            kind = descriptor.supports();
        } catch (RuntimeException error) {
            throw new ResourceLocalizationDescriptorException(
                    "Localization descriptor " + descriptor.getClass().getName() + " cannot identify its resource type",
                    error);
        }
        if (kind == null) {
            throw new ResourceLocalizationDescriptorException(
                    "Localization descriptor " + descriptor.getClass().getName() + " has no resource type");
        }
        return kind;
    }

    private void addExplicit(
            List<ResourceLocalizationDescriptor> result,
            ResourceLocalizationDescriptor declarations,
            List<ResourceLocalizationDescriptor> explicit,
            Locale locale) {
        if (explicit.size() > 1) {
            throw new ResourceLocalizationDescriptorException(
                    "Multiple localization descriptors declare " + resolveKind(explicit.getFirst()));
        }
        if (explicit.isEmpty()) {
            return;
        }
        if (declarations == null) {
            var descriptor =
                    localizer.localize(explicit.getFirst(), explicit.getFirst().getClass(), locale);
            CombinedResourceLocalizationDescriptor.validate(descriptor, resolveKind(descriptor));
            result.add(descriptor);
            return;
        }
        var descriptor =
                localizer.localize(explicit.getFirst(), explicit.getFirst().getClass(), locale);
        var combined = CombinedResourceLocalizationDescriptor.combine(declarations, descriptor)
                .orElseThrow(() -> new ResourceLocalizationDescriptorException("Localization descriptor for "
                        + resolveKind(descriptor) + " conflicts with its annotation declaration"));
        result.add(combined);
    }

    private Map<GroupVersionKind, ResourceLocalizationDescriptor> annotationDescriptors(Locale locale) {
        var result = new LinkedHashMap<GroupVersionKind, ResourceLocalizationDescriptor>();
        for (var scheme : schemes.schemes()) {
            if (annotations.fields(scheme.type()).isEmpty()) {
                continue;
            }
            var descriptor = annotations.descriptor(scheme.type());
            result.put(scheme.groupVersionKind(), localizer.localize(descriptor, scheme.type(), locale));
        }
        return result;
    }

    private static Locale locale(ContextView context) {
        return context.getOrDefault(Locale.class, LocaleContextHolder.getLocale());
    }
}
