package run.halo.app.theme.finders.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import run.halo.app.core.counter.CounterService;
import run.halo.app.core.counter.CounterStats;
import run.halo.app.core.extension.content.Category;
import run.halo.app.core.extension.content.Post;
import run.halo.app.extension.ListOptions;
import run.halo.app.extension.ReactivePresentationExtensionClient;

@ExtendWith(MockitoExtension.class)
class SiteStatsFinderImplTest {

    @Mock
    ReactivePresentationExtensionClient client;

    @Mock
    CounterService counterService;

    SiteStatsFinderImpl finder;

    @BeforeEach
    void setUp() {
        finder = new SiteStatsFinderImpl(client, counterService);
    }

    @Test
    void shouldAggregateStatsFromCounterService() {
        when(counterService.getStats()).thenReturn(Mono.just(new CounterStats(100, 20, 15, 5)));
        when(client.countBy(eq(Post.class), any(ListOptions.class))).thenReturn(Mono.just(7L));
        when(client.countBy(eq(Category.class), any(ListOptions.class))).thenReturn(Mono.just(3L));

        StepVerifier.create(finder.getStats())
                .assertNext(stats -> {
                    assertThat(stats.getVisit()).isEqualTo(100);
                    assertThat(stats.getComment()).isEqualTo(15);
                    assertThat(stats.getUpvote()).isEqualTo(5);
                    assertThat(stats.getPost()).isEqualTo(7);
                    assertThat(stats.getCategory()).isEqualTo(3);
                })
                .verifyComplete();
    }
}
