package run.halo.app.localization;

import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;

import com.fasterxml.jackson.databind.json.JsonMapper;
import reactor.core.publisher.Mono;
import run.halo.app.extension.ReactiveExtensionClient;
import run.halo.app.extension.ReactivePresentationExtensionClient;
import run.halo.app.plugin.extensionpoint.ExtensionGetter;

/** Real presentation boundaries for Finder regression fixtures. */
public final class PresentationTestSupport {
    private static final JsonMapper MAPPER =
            JsonMapper.builder().findAndAddModules().build();

    private PresentationTestSupport() {}

    public static ReactivePresentationExtensionClient client(ReactiveExtensionClient source) {
        return client(source, (ResourceLocalizationProvider) null);
    }

    public static ReactivePresentationExtensionClient client(
            ReactiveExtensionClient source, ResourceLocalizationProvider provider) {
        return new DefaultReactivePresentationExtensionClient(source, service(provider));
    }

    public static ResourcePresentationService service() {
        return service(null);
    }

    public static ResourcePresentationService service(ResourceLocalizationProvider provider) {
        var extensions = mock(ExtensionGetter.class);
        lenient()
                .when(extensions.getEnabledExtension(ResourceLocalizationProvider.class))
                .thenReturn(Mono.justOrEmpty(provider));
        return new DefaultResourcePresentationService(extensions, MAPPER);
    }
}
