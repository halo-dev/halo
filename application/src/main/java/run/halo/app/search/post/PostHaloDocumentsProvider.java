package run.halo.app.search.post;

import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import run.halo.app.content.ContentWrapper;
import run.halo.app.content.PostService;
import run.halo.app.core.extension.content.Post;
import run.halo.app.extension.ExtensionUtil;
import run.halo.app.extension.ListOptions;
import run.halo.app.extension.ReactiveExtensionClient;
import run.halo.app.extension.Ref;
import run.halo.app.extension.index.query.Queries;
import run.halo.app.extension.router.selector.FieldSelector;
import run.halo.app.infra.ReactiveExtensionPaginatedOperator;
import run.halo.app.search.HaloDocument;
import run.halo.app.search.HaloDocumentsProvider;

@Component
public class PostHaloDocumentsProvider implements HaloDocumentsProvider {

    public static final String POST_DOCUMENT_TYPE = "post.content.halo.run";

    private final ReactiveExtensionPaginatedOperator paginatedOperator;

    private final PostService postService;

    private final ReactiveExtensionClient client;

    public PostHaloDocumentsProvider(
            ReactiveExtensionPaginatedOperator paginatedOperator,
            PostService postService,
            ReactiveExtensionClient client) {
        this.paginatedOperator = paginatedOperator;
        this.postService = postService;
        this.client = client;
    }

    @Override
    public Flux<HaloDocument> fetchAll() {
        // make sure the posts are published, public visible and not deleted.
        var options = new ListOptions();
        var noteDeleted = Queries.isNull("metadata.deletionTimestamp");
        options.setFieldSelector(FieldSelector.of(noteDeleted));
        return paginatedOperator.list(Post.class, options).flatMap(this::toHaloDocument);
    }

    @Override
    public Mono<HaloDocument> fetchByRef(Ref ref) {
        if (ref == null || !Ref.groupKindEquals(ref, Post.GVK)) {
            return Mono.empty();
        }
        var name = ref.getName();
        if (!StringUtils.hasText(name)) {
            return Mono.empty();
        }
        return client.fetch(Post.class, name)
                .filter(post -> !ExtensionUtil.isDeleted(post))
                .flatMap(this::toHaloDocument);
    }

    private Mono<HaloDocument> toHaloDocument(Post post) {
        return postService
                .getReleaseContent(post)
                .switchIfEmpty(Mono.fromSupplier(() ->
                        ContentWrapper.builder().content("").raw("").rawType("").build()))
                .map(contentWrapper -> convert(post, contentWrapper));
    }

    @Override
    public String getType() {
        return POST_DOCUMENT_TYPE;
    }

    /**
     * Converts post to HaloDocument.
     *
     * @param post post detail
     * @param content post content
     * @return halo document
     */
    public static HaloDocument convert(Post post, ContentWrapper content) {
        var haloDoc = new HaloDocument();
        var spec = post.getSpec();
        haloDoc.setMetadataName(post.getMetadata().getName());
        haloDoc.setResourceRef(Ref.of(post));
        haloDoc.setType(POST_DOCUMENT_TYPE);
        haloDoc.setId(POST_DOCUMENT_TYPE + '-' + post.getMetadata().getName());
        haloDoc.setTitle(spec.getTitle());
        haloDoc.setDescription(post.getStatus().getExcerpt());
        haloDoc.setPublished(Post.isPublished(post.getMetadata()));
        haloDoc.setRecycled(Post.isRecycled(post.getMetadata()));
        haloDoc.setExposed(Post.isPublic(spec));
        haloDoc.setContent(content.getContent());
        haloDoc.setTags(spec.getTags());
        haloDoc.setCategories(spec.getCategories());
        haloDoc.setOwnerName(spec.getOwner());
        haloDoc.setUpdateTimestamp(spec.getPublishTime());
        haloDoc.setCreationTimestamp(post.getMetadata().getCreationTimestamp());
        haloDoc.setPermalink(post.getStatus().getPermalink());
        return haloDoc;
    }
}
