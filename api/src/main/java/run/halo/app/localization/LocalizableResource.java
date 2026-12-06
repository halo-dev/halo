package run.halo.app.localization;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Supplies catalog metadata for an explicitly registered, annotated Extension class. Extension identity still uses its
 * GVK and metadata name. This annotation does not register an endpoint, authorize a read or enable classpath scanning.
 *
 * <pre>{@code
 * @GVK(group = "example.shop", version = "v1alpha1", kind = "Product", plural = "products", singular = "product")
 * @LocalizableResource(label = "Products")
 * class Product extends AbstractExtension {
 *     @Localizable(key = "title")
 *     @LocalizableSearchTitle
 *     private String title;
 * }
 * }</pre>
 *
 * @since 2.28.0
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface LocalizableResource {
    /**
     * Catalog label as a message code for the owning Core or plugin message bundle. The declared value is used when no
     * message exists, so existing literal labels remain supported.
     */
    String label() default "";
}
