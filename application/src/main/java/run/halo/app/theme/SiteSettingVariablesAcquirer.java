package run.halo.app.theme;

import java.util.Map;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import run.halo.app.extension.ConfigMap;
import run.halo.app.extension.Metadata;
import run.halo.app.infra.ExternalUrlSupplier;
import run.halo.app.infra.SystemConfigFetcher;
import run.halo.app.infra.SystemSetting;
import run.halo.app.infra.SystemVersionSupplier;
import run.halo.app.localization.LocalizationContext;
import run.halo.app.localization.ResourceLocalizationService;
import run.halo.app.theme.finders.vo.SiteSettingVo;

/**
 * Site setting variables acquirer.
 *
 * @author guqing
 * @since 2.0.0
 */
@Component
@AllArgsConstructor
public class SiteSettingVariablesAcquirer implements ViewContextBasedVariablesAcquirer {

    private final SystemConfigFetcher environmentFetcher;
    private final ExternalUrlSupplier externalUrlSupplier;
    private final SystemVersionSupplier systemVersionSupplier;
    private final ResourceLocalizationService localizationService;

    @Override
    public Mono<Map<String, Object>> acquire(ServerWebExchange exchange) {
        return environmentFetcher
                .getConfig()
                .flatMap(config -> localizedSite(config, exchange))
                .map(site -> Map.<String, Object>of("site", site));
    }

    private Mono<SiteSettingVo> localizedSite(Map<String, String> config, ServerWebExchange exchange) {
        var source = systemConfig(config);
        return LocalizationContext.current()
                .flatMap(context -> localizationService
                        .localizeSettings(source, context)
                        .defaultIfEmpty(source)
                        .map(projected -> site(projected.getData(), exchange, context)))
                .switchIfEmpty(Mono.fromSupplier(() -> site(config, exchange, null)));
    }

    private static ConfigMap systemConfig(Map<String, String> data) {
        var config = new ConfigMap();
        config.setMetadata(new Metadata());
        config.getMetadata().setName(SystemSetting.SYSTEM_CONFIG);
        config.setData(data);
        return config;
    }

    private SiteSettingVo site(Map<String, String> data, ServerWebExchange exchange, LocalizationContext context) {
        var site = SiteSettingVo.from(data)
                .withUrl(externalUrlSupplier.getURL(exchange.getRequest()))
                .withVersion(systemVersionSupplier.get().toString());
        if (context == null) {
            return site;
        }
        return site.withLanguage(context.targetLocale().toLanguageTag());
    }
}
