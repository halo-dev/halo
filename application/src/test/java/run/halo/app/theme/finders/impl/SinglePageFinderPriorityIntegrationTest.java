package run.halo.app.theme.finders.impl;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import run.halo.app.core.counter.MeterUtils;
import run.halo.app.core.extension.Counter;
import run.halo.app.core.extension.content.Post;
import run.halo.app.core.extension.content.SinglePage;
import run.halo.app.extension.Extension;
import run.halo.app.extension.ExtensionStoreUtil;
import run.halo.app.extension.Metadata;
import run.halo.app.extension.ReactiveExtensionClient;
import run.halo.app.extension.SchemeManager;
import run.halo.app.extension.index.IndexEngine;
import run.halo.app.extension.store.ReactiveExtensionStoreClient;
import run.halo.app.theme.finders.SinglePageFinder;

@DirtiesContext
@SpringBootTest(properties = "halo.work-dir=${java.io.tmpdir}/halo-single-page-priority-test")
class SinglePageFinderPriorityIntegrationTest {

    private static final Duration TIMEOUT = Duration.ofSeconds(20);

    @Autowired
    SinglePageFinder finder;

    @Autowired
    ReactiveExtensionClient client;

    @Autowired
    ReactiveExtensionStoreClient storeClient;

    @Autowired
    SchemeManager schemeManager;

    @Autowired
    IndexEngine indexEngine;

    private final List<Extension> created = new ArrayList<>();

    @AfterEach
    void cleanUp() {
        for (var extension : created.reversed()) {
            var name = ExtensionStoreUtil.buildStoreName(
                    schemeManager.get(extension.getClass()),
                    extension.getMetadata().getName());
            var stored = storeClient.fetchByName(name).block(TIMEOUT);
            if (stored != null) {
                storeClient.delete(name, stored.getVersion()).block(TIMEOUT);
            }
            indexEngine.delete(List.of(extension));
        }
        created.clear();
    }

    @Test
    void listOrdersPinnedPagesByDescendingPriorityAndPlacesUnpinnedLast() {
        page("pinned-low", true, 1);
        page("pinned-high", true, 10);
        page("pinned-middle", true, 5);
        page("unpinned-a", false, 0);
        page("unpinned-b", false, 100);

        var result = finder.list(1, 10).block(TIMEOUT);
        assertThat(result).isNotNull();
        assertThat(result.getItems())
                .extracting(page -> page.getMetadata().getName())
                .containsExactly("pinned-high", "pinned-middle", "pinned-low", "unpinned-a", "unpinned-b");
    }

    private void page(String name, boolean pinned, int priority) {
        var page = new SinglePage();
        page.setMetadata(new Metadata());
        page.getMetadata().setName(name);
        page.getMetadata().setLabels(new HashMap<>(Map.of(SinglePage.PUBLISHED_LABEL, Boolean.TRUE.toString())));
        var spec = new SinglePage.SinglePageSpec();
        spec.setTitle(name);
        spec.setSlug(name);
        spec.setOwner("author");
        spec.setDeleted(false);
        spec.setPublish(true);
        spec.setPinned(pinned);
        spec.setVisible(Post.VisibleEnum.PUBLIC);
        spec.setPriority(priority);
        spec.setAllowComment(true);
        var excerpt = new Post.Excerpt();
        excerpt.setAutoGenerate(true);
        excerpt.setRaw("");
        spec.setExcerpt(excerpt);
        page.setSpec(spec);
        page.setStatus(new SinglePage.SinglePageStatus());
        save(page);

        var counter = new Counter();
        counter.setMetadata(new Metadata());
        counter.getMetadata().setName(MeterUtils.nameOf(SinglePage.class, name));
        counter.setVisit(0);
        counter.setUpvote(0);
        counter.setTotalComment(0);
        counter.setApprovedComment(0);
        save(counter);
    }

    private <T extends Extension> void save(T resource) {
        created.add(client.create(resource).block(TIMEOUT));
    }
}
