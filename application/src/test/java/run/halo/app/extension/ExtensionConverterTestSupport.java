package run.halo.app.extension;

public final class ExtensionConverterTestSupport {

    private ExtensionConverterTestSupport() {}

    public static ExtensionConverter newJsonConverter(SchemeManager schemeManager) {
        return new JSONExtensionConverter(schemeManager);
    }
}
