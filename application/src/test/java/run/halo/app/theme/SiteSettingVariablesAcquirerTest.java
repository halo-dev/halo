package run.halo.app.theme;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.github.zafarkhaja.semver.Version;
import java.net.MalformedURLException;
import java.net.URL;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import run.halo.app.extension.ConfigMap;
import run.halo.app.infra.ExternalUrlSupplier;
import run.halo.app.infra.SystemConfigFetcher;
import run.halo.app.infra.SystemSetting;
import run.halo.app.infra.SystemVersionSupplier;
import run.halo.app.localization.LocalizationContext;
import run.halo.app.localization.LocalizationScope;
import run.halo.app.localization.ResourcePresentationService;
import run.halo.app.theme.finders.vo.SiteSettingVo;

/**
 * Tests for {@link SiteSettingVariablesAcquirer}.
 *
 * @author guqing
 * @since 2.0.0
 */
@ExtendWith(MockitoExtension.class)
class SiteSettingVariablesAcquirerTest {
    @Mock
    private ExternalUrlSupplier externalUrlSupplier;

    @Mock
    private SystemVersionSupplier systemVersionSupplier;

    @Mock
    private SystemConfigFetcher environmentFetcher;

    @Mock
    private ResourcePresentationService presentationService;

    @InjectMocks
    private SiteSettingVariablesAcquirer siteSettingVariablesAcquirer;

    @Test
    void acquiresMergedSettingsWithoutLocalizationContext() throws MalformedURLException {
        var url = new URL("https://halo.run");
        when(externalUrlSupplier.getURL(any())).thenReturn(url);
        when(systemVersionSupplier.get()).thenReturn(Version.parse("0.0.0-alpha.1"));
        when(environmentFetcher.getConfig()).thenReturn(Mono.just(sourceData()));

        siteSettingVariablesAcquirer
                .acquire(mockExchange())
                .as(StepVerifier::create)
                .assertNext(result -> {
                    var site = (SiteSettingVo) result.get("site");
                    assertThat(site.title()).isEqualTo("源站点");
                    assertThat(site.subtitle()).isEqualTo("源副标题");
                    assertThat(site.logo()).isEqualTo("/logo.png");
                    assertThat(site.darkLogo()).isEqualTo("/dark-logo.png");
                    assertThat(site.language()).isEqualTo("zh-CN");
                    assertThat(site.url()).isEqualTo(url);
                    assertThat(site.version()).isEqualTo("0.0.0-alpha.1");
                    assertThat(site.post().postPageSize()).isEqualTo(10);
                })
                .verifyComplete();

        verify(presentationService, never()).presentSettings(any());
    }

    @Test
    void localizesMergedSettingsForThePublicLanguage() throws MalformedURLException {
        var url = new URL("https://halo.run");
        var context = new LocalizationContext(Locale.CHINA, Locale.ENGLISH, List.of(), LocalizationScope.PUBLIC_PAGE);
        when(externalUrlSupplier.getURL(any())).thenReturn(url);
        when(systemVersionSupplier.get()).thenReturn(Version.parse("0.0.0-alpha.1"));
        when(environmentFetcher.getConfig()).thenReturn(Mono.just(sourceData()));
        when(presentationService.presentSettings(any())).thenAnswer(invocation -> {
            var source = invocation.<ConfigMap>getArgument(0);
            assertThat(source.getMetadata().getName()).isEqualTo(SystemSetting.SYSTEM_CONFIG);
            assertThat(source.getData()).containsEntry("post", "{\"postPageSize\":10}");
            var projected = new ConfigMap();
            projected.setMetadata(source.getMetadata());
            projected.setData(Map.of(
                    "basic", "{\"title\":\"Site\",\"subtitle\":\"Subtitle\",\"language\":\"zh-CN\"}",
                    "seo", "{\"blockSpiders\":true,\"keywords\":\"Keywords\",\"description\":\"Description\"}"));
            return Mono.just(projected);
        });

        siteSettingVariablesAcquirer
                .acquire(mockExchange())
                .contextWrite(ctx -> ctx.put(LocalizationContext.class, context))
                .as(StepVerifier::create)
                .assertNext(result -> {
                    var site = (SiteSettingVo) result.get("site");
                    assertThat(site.title()).isEqualTo("Site");
                    assertThat(site.subtitle()).isEqualTo("Subtitle");
                    assertThat(site.language()).isEqualTo("en");
                    assertThat(site.seo().description()).isEqualTo("Description");
                    assertThat(site.seo().keywords()).isEqualTo("Keywords");
                    assertThat(site.seo().blockSpiders()).isTrue();
                })
                .verifyComplete();
    }

    private static ServerWebExchange mockExchange() {
        var exchange = mock(ServerWebExchange.class);
        when(exchange.getRequest()).thenReturn(mock(ServerHttpRequest.class));
        return exchange;
    }

    private static Map<String, String> sourceData() {
        return Map.of(
                "basic",
                "{\"title\":\"源站点\",\"subtitle\":\"源副标题\",\"logo\":\"/logo.png\","
                        + "\"darkLogo\":\"/dark-logo.png\",\"language\":\"zh-CN\"}",
                "seo",
                "{\"blockSpiders\":true,\"keywords\":\"原关键词\",\"description\":\"原描述\"}",
                "post",
                "{\"postPageSize\":10}");
    }
}
