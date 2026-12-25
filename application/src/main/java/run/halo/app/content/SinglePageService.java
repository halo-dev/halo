package run.halo.app.content;

import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import run.halo.app.core.extension.content.SinglePage;
import run.halo.app.extension.ListResult;
import run.halo.app.extension.Ref;

/**
 * Single page service.
 *
 * @author guqing
 * @since 2.0.0
 */
public interface SinglePageService {

    Mono<ContentWrapper> getHeadContent(String singlePageName);

    Mono<ContentWrapper> getReleaseContent(String singlePageName);

    Mono<ContentWrapper> getContent(String snapshotName, String baseSnapshotName);

    Mono<ContentWrapper> getContent(String snapshotName, String baseSnapshotName, Ref subjectRef);

    Flux<ListedSnapshotDto> listSnapshots(String pageName);

    Mono<ListResult<ListedSinglePage>> list(SinglePageQuery listRequest);

    Mono<SinglePageStatusCounts> getStatusCounts(SinglePageQuery query);

    Mono<SinglePage> draft(SinglePageRequest pageRequest);

    Mono<SinglePage> update(SinglePageRequest pageRequest);

    Mono<SinglePage> revertToSpecifiedSnapshot(String pageName, String snapshotName);

    Mono<ContentWrapper> deleteContent(String postName, String snapshotName);
}
