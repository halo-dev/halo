package run.halo.app.plugin;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ConfigurableApplicationContext;
import run.halo.app.extension.ReactivePresentationExtensionClient;
import run.halo.app.localization.ResourcePresentationService;

/**
 * Tests for {@link SharedApplicationContextFactory}.
 *
 * @author guqing
 * @since 2.0.0
 */
@SpringBootTest
class SharedApplicationContextFactoryTest {

    @Autowired
    ApplicationContext applicationContext;

    @Test
    void createSharedApplicationContext() {
        var sharedContext = SharedApplicationContextFactory.create(applicationContext);
        assertNotNull(sharedContext);
        assertNotNull(sharedContext.getBean("resourcePresentationService", ResourcePresentationService.class));
        assertNotNull(sharedContext.getBean(
                "reactivePresentationExtensionClient", ReactivePresentationExtensionClient.class));
        ((ConfigurableApplicationContext) sharedContext).close();
    }
}
