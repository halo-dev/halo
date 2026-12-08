package run.halo.app.content.comment;

import static org.apache.commons.lang3.StringUtils.defaultIfBlank;

import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import lombok.Builder;
import lombok.RequiredArgsConstructor;
import lombok.experimental.UtilityClass;
import org.apache.commons.lang3.StringUtils;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.util.Assert;
import run.halo.app.content.NotificationReasonConst;
import run.halo.app.core.extension.User;
import run.halo.app.core.extension.content.Comment;
import run.halo.app.core.extension.content.Post;
import run.halo.app.core.extension.content.Reply;
import run.halo.app.core.extension.content.SinglePage;
import run.halo.app.event.post.CommentCreatedEvent;
import run.halo.app.event.post.ReplyApprovedEvent;
import run.halo.app.event.post.ReplyCreatedEvent;
import run.halo.app.extension.ExtensionClient;
import run.halo.app.extension.ExtensionUtil;
import run.halo.app.extension.GroupVersionKind;
import run.halo.app.extension.Ref;
import run.halo.app.infra.ExternalLinkProcessor;
import run.halo.app.infra.utils.JacksonUtils;
import run.halo.app.infra.utils.ReactiveUtils;
import run.halo.app.notification.NotificationCenter;
import run.halo.app.notification.NotificationContext;
import run.halo.app.notification.UserIdentity;
import run.halo.app.plugin.extensionpoint.ExtensionGetter;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * Notification reason publisher for {@link Comment} and {@link Reply}.
 *
 * @author guqing
 * @since 2.9.0
 */
@Component
@RequiredArgsConstructor
public class CommentNotificationReasonPublisher {
    private static final JsonMapper JSON_MAPPER = JacksonUtils.MAPPER;
    private static final Duration BLOCKING_TIMEOUT = ReactiveUtils.DEFAULT_TIMEOUT;
    private static final GroupVersionKind POST_GVK = GroupVersionKind.fromExtension(Post.class);
    private static final GroupVersionKind PAGE_GVK = GroupVersionKind.fromExtension(SinglePage.class);

    private final ExtensionClient client;
    private final NewCommentOnPostReasonPublisher newCommentOnPostReasonPublisher;
    private final NewCommentOnPageReasonPublisher newCommentOnPageReasonPublisher;
    private final NewReplyReasonPublisher newReplyReasonPublisher;

    /** On new comment. */
    @Async
    @EventListener(CommentCreatedEvent.class)
    public void onNewComment(CommentCreatedEvent event) {
        Comment comment = event.getComment();
        if (isPostComment(comment)) {
            newCommentOnPostReasonPublisher.publishReasonBy(comment);
        } else if (isPageComment(comment)) {
            newCommentOnPageReasonPublisher.publishReasonBy(comment);
        }
    }

    /** On new reply. */
    @Async
    @EventListener(ReplyCreatedEvent.class)
    public void onNewReply(ReplyCreatedEvent event) {
        Reply reply = event.getReply();
        // Notify only if the reply is approved. Replies waiting for review will be notified by
        // {@link #onReplyApproved(ReplyApprovedEvent)} after they get approved.
        if (!Boolean.TRUE.equals(reply.getSpec().getApproved())) {
            return;
        }
        publishNewReplyReason(reply);
    }

    /** On reply approved. */
    @Async
    @EventListener(ReplyApprovedEvent.class)
    public void onReplyApproved(ReplyApprovedEvent event) {
        var replyName = event.getReply().getMetadata().getName();
        // The reply may have been unapproved or deleted before this async listener runs.
        client.fetch(Reply.class, replyName)
                .filter(reply -> !ExtensionUtil.isDeleted(reply))
                .filter(reply -> Boolean.TRUE.equals(reply.getSpec().getApproved()))
                .ifPresent(this::publishNewReplyReason);
    }

    private void publishNewReplyReason(Reply reply) {
        var commentName = reply.getSpec().getCommentName();
        client.fetch(Comment.class, commentName)
                .ifPresent(comment -> newReplyReasonPublisher.publishReasonBy(reply, comment));
    }

    boolean isPostComment(Comment comment) {
        return Ref.groupKindEquals(comment.getSpec().getSubjectRef(), POST_GVK);
    }

    boolean isPageComment(Comment comment) {
        return Ref.groupKindEquals(comment.getSpec().getSubjectRef(), PAGE_GVK);
    }

    static UserIdentity identityFrom(Comment.CommentOwner owner) {
        if (Comment.CommentOwner.KIND_EMAIL.equals(owner.getKind())) {
            return UserIdentity.anonymousWithEmail(owner.getName());
        }
        return UserIdentity.of(owner.getName());
    }

    /** Comment content converter, convert relative links to absolute links. */
    @Component
    @RequiredArgsConstructor
    static class CommentContentConverter {
        private final ExternalLinkProcessor externalLinkProcessor;

        /**
         * Convert relative links to absolute links.
         *
         * @param content the content to convert
         * @return the converted content
         */
        public String convertRelativeLinks(String content) {
            Document parse = Jsoup.parse(content);
            parse.select("img").forEach(element -> {
                var src = element.attr("src");
                element.attr("src", externalLinkProcessor.processLink(src));
            });
            return parse.body().html();
        }
    }

    @Component
    @RequiredArgsConstructor
    static class NewCommentOnPostReasonPublisher {

        private final ExtensionClient client;
        private final NotificationCenter notificationCenter;
        private final ExternalLinkProcessor externalLinkProcessor;
        private final CommentContentConverter commentContentConverter;

        public void publishReasonBy(Comment comment) {
            Ref subjectRef = comment.getSpec().getSubjectRef();
            Post post = client.fetch(Post.class, subjectRef.getName()).orElseThrow();
            if (doNotEmitReason(comment, post)) {
                return;
            }
            var postOwner = post.getSpec().getOwner();
            if (StringUtils.isBlank(postOwner)) {
                return;
            }

            String postUrl =
                    externalLinkProcessor.processLink(post.getStatusOrDefault().getPermalink());
            var subject = NotificationContext.Subject.builder()
                    .apiVersion(post.getApiVersion())
                    .kind(post.getKind())
                    .name(subjectRef.getName())
                    .title(post.getSpec().getTitle())
                    .url(postUrl)
                    .build();
            Comment.CommentOwner owner = comment.getSpec().getOwner();
            notificationCenter
                    .send(builder -> {
                        var attributes = CommentOnPostReasonData.builder()
                                .postName(subjectRef.getName())
                                .postOwner(postOwner)
                                .postTitle(post.getSpec().getTitle())
                                .postUrl(postUrl)
                                .commentUrl(CommentPermalinkService.getPermalink(
                                        postUrl, comment.getMetadata().getName(), null))
                                .commenter(owner.getDisplayName())
                                .content(commentContentConverter.convertRelativeLinks(
                                        comment.getSpec().getContent()))
                                .commentName(comment.getMetadata().getName())
                                .build();
                        builder.reasonType(NotificationReasonConst.NEW_COMMENT_ON_POST)
                                .recipient(UserIdentity.of(postOwner))
                                .attributes(ReasonDataConverter.toAttributeMap(attributes))
                                .subject(subject);
                    })
                    .block(BLOCKING_TIMEOUT);
        }

        boolean doNotEmitReason(Comment comment, Post post) {
            Comment.CommentOwner commentOwner = comment.getSpec().getOwner();
            return isPostOwner(post, commentOwner);
        }

        boolean isPostOwner(Post post, Comment.CommentOwner commentOwner) {
            String kind = commentOwner.getKind();
            String name = commentOwner.getName();
            var postOwner = post.getSpec().getOwner();
            if (Comment.CommentOwner.KIND_EMAIL.equals(kind)) {
                return client.fetch(User.class, postOwner)
                        .filter(user -> name.equals(user.getSpec().getEmail()))
                        .isPresent();
            }
            return name.equals(postOwner);
        }

        @Builder
        record CommentOnPostReasonData(
                String postName,
                String postOwner,
                String postTitle,
                String postUrl,
                String commentUrl,
                String commenter,
                String content,
                String commentName) {}
    }

    @Component
    @RequiredArgsConstructor
    static class NewCommentOnPageReasonPublisher {
        private final ExtensionClient client;
        private final NotificationCenter notificationCenter;
        private final ExternalLinkProcessor externalLinkProcessor;
        private final CommentContentConverter commentContentConverter;

        public void publishReasonBy(Comment comment) {
            Ref subjectRef = comment.getSpec().getSubjectRef();
            var singlePage =
                    client.fetch(SinglePage.class, subjectRef.getName()).orElseThrow();

            if (doNotEmitReason(comment, singlePage)) {
                return;
            }
            var pageOwner = singlePage.getSpec().getOwner();
            if (StringUtils.isBlank(pageOwner)) {
                return;
            }

            var pageUrl = externalLinkProcessor.processLink(
                    singlePage.getStatusOrDefault().getPermalink());

            var subject = NotificationContext.Subject.builder()
                    .apiVersion(singlePage.getApiVersion())
                    .kind(singlePage.getKind())
                    .name(subjectRef.getName())
                    .title(singlePage.getSpec().getTitle())
                    .url(pageUrl)
                    .build();

            Comment.CommentOwner owner = comment.getSpec().getOwner();
            notificationCenter
                    .send(builder -> {
                        var attributes = CommentOnPageReasonData.builder()
                                .pageName(subjectRef.getName())
                                .pageOwner(pageOwner)
                                .pageTitle(singlePage.getSpec().getTitle())
                                .pageUrl(pageUrl)
                                .commentUrl(CommentPermalinkService.getPermalink(
                                        pageUrl, comment.getMetadata().getName(), null))
                                .commenter(defaultIfBlank(owner.getDisplayName(), owner.getName()))
                                .content(commentContentConverter.convertRelativeLinks(
                                        comment.getSpec().getContent()))
                                .commentName(comment.getMetadata().getName())
                                .build();
                        builder.reasonType(NotificationReasonConst.NEW_COMMENT_ON_PAGE)
                                .recipient(UserIdentity.of(pageOwner))
                                .attributes(ReasonDataConverter.toAttributeMap(attributes))
                                .subject(subject);
                    })
                    .block(BLOCKING_TIMEOUT);
        }

        public boolean doNotEmitReason(Comment comment, SinglePage page) {
            Comment.CommentOwner commentOwner = comment.getSpec().getOwner();
            return isPageOwner(page, commentOwner);
        }

        boolean isPageOwner(SinglePage page, Comment.CommentOwner commentOwner) {
            String kind = commentOwner.getKind();
            String name = commentOwner.getName();
            var pageOwner = page.getSpec().getOwner();
            if (Comment.CommentOwner.KIND_EMAIL.equals(kind)) {
                return client.fetch(User.class, pageOwner)
                        .filter(user -> name.equals(user.getSpec().getEmail()))
                        .isPresent();
            }
            return name.equals(pageOwner);
        }

        @Builder
        record CommentOnPageReasonData(
                String pageName,
                String pageOwner,
                String pageTitle,
                String pageUrl,
                String commentUrl,
                String commenter,
                String content,
                String commentName) {}
    }

    @UtilityClass
    static class ReasonDataConverter {
        public static <T> Map<String, Object> toAttributeMap(T data) {
            Assert.notNull(data, "Reason attributes must not be null");
            return JSON_MAPPER.convertValue(data, new TypeReference<>() {});
        }
    }

    @Component
    @RequiredArgsConstructor
    static class NewReplyReasonPublisher {
        private final ExtensionClient client;
        private final NotificationCenter notificationCenter;
        private final ExtensionGetter extensionGetter;
        private final CommentContentConverter commentContentConverter;
        private final ExternalLinkProcessor externalLinkProcessor;

        public void publishReasonBy(Reply reply, Comment comment) {
            boolean isQuoteReply = StringUtils.isNotBlank(reply.getSpec().getQuoteReply());

            Optional<Reply> quoteReplyOptional = Optional.of(isQuoteReply)
                    .filter(Boolean::booleanValue)
                    .flatMap(
                            isQuote -> client.fetch(Reply.class, reply.getSpec().getQuoteReply()));

            if (doNotEmitReason(reply, quoteReplyOptional.orElse(null), comment)) {
                return;
            }

            var subjectApiVersion = quoteReplyOptional.map(Reply::getApiVersion).orElseGet(comment::getApiVersion);
            var subjectKind = quoteReplyOptional.map(Reply::getKind).orElseGet(comment::getKind);
            var subjectName = quoteReplyOptional
                    .map(quoteReply -> quoteReply.getMetadata().getName())
                    .orElseGet(() -> comment.getMetadata().getName());

            var reasonSubjectTitle = quoteReplyOptional
                    .map(quoteReply -> quoteReply.getSpec().getContent())
                    .orElse(comment.getSpec().getContent());

            var quoteReplyContent = quoteReplyOptional
                    .map(quoteReply -> commentContentConverter.convertRelativeLinks(
                            quoteReply.getSpec().getContent()))
                    .orElse(null);
            var replyOwner = reply.getSpec().getOwner();

            var repliedOwner = quoteReplyOptional
                    .map(quoteReply -> quoteReply.getSpec().getOwner())
                    .orElseGet(() -> comment.getSpec().getOwner());
            var repliedIdentity = identityFrom(repliedOwner);
            if (StringUtils.isBlank(repliedIdentity.name())) {
                return;
            }
            var parentPublic = Boolean.TRUE.equals(comment.getSpec().getApproved())
                    && !Boolean.TRUE.equals(comment.getSpec().getHidden());
            var isOriginalCommentOwner =
                    repliedOwner.getKind().equals(comment.getSpec().getOwner().getKind())
                            && repliedOwner
                                    .getName()
                                    .equals(comment.getSpec().getOwner().getName());

            var reasonAttributesBuilder = NewReplyReasonData.builder()
                    .commentContent(
                            parentPublic || isOriginalCommentOwner
                                    ? commentContentConverter.convertRelativeLinks(
                                            comment.getSpec().getContent())
                                    : "")
                    .isQuoteReply(isQuoteReply)
                    .quoteContent(quoteReplyContent)
                    .commentName(comment.getMetadata().getName())
                    .replier(defaultIfBlank(replyOwner.getDisplayName(), replyOwner.getName()))
                    .content(commentContentConverter.convertRelativeLinks(
                            reply.getSpec().getContent()))
                    .replyName(reply.getMetadata().getName())
                    .replyOwner(identityFrom(replyOwner).name())
                    .repliedOwner(repliedIdentity.name());

            getCommentSubjectDisplay(comment.getSpec().getSubjectRef()).ifPresent(subject -> {
                var subjectUrl = externalLinkProcessor.processLink(subject.url());
                reasonAttributesBuilder.commentSubjectTitle(subject.title());
                reasonAttributesBuilder.commentSubjectUrl(subjectUrl);
                var recipientCanOpen =
                        User.KIND.equals(repliedOwner.getKind()) && (parentPublic || isOriginalCommentOwner);
                var publicReply =
                        parentPublic && !Boolean.TRUE.equals(reply.getSpec().getHidden());
                if (Boolean.TRUE.equals(reply.getSpec().getApproved()) && (publicReply || recipientCanOpen)) {
                    reasonAttributesBuilder.replyUrl(CommentPermalinkService.getPermalink(
                            subjectUrl,
                            comment.getMetadata().getName(),
                            reply.getMetadata().getName()));
                }
            });

            notificationCenter
                    .send(builder -> {
                        var data = ReasonDataConverter.toAttributeMap(reasonAttributesBuilder.build());
                        builder.reasonType(NotificationReasonConst.SOMEONE_REPLIED_TO_YOU)
                                .recipient(repliedIdentity)
                                .attributes(data)
                                .subject(NotificationContext.Subject.builder()
                                        .apiVersion(subjectApiVersion)
                                        .kind(subjectKind)
                                        .name(subjectName)
                                        .title(reasonSubjectTitle)
                                        .build());
                    })
                    .block(BLOCKING_TIMEOUT);
        }

        /** To be compatible with older versions, it may be empty, so use optional. */
        @SuppressWarnings("unchecked")
        Optional<CommentSubject.SubjectDisplay> getCommentSubjectDisplay(Ref ref) {
            return extensionGetter
                    .getExtensions(CommentSubject.class)
                    .filter(commentSubject -> commentSubject.supports(ref))
                    .next()
                    .flatMap(subject -> subject.getSubjectDisplay(ref.getName()))
                    .blockOptional(BLOCKING_TIMEOUT);
        }

        boolean doNotEmitReason(Reply currentReply, Reply quoteReply, Comment comment) {
            boolean isQuoteReply = StringUtils.isNotBlank(currentReply.getSpec().getQuoteReply());

            if (isQuoteReply && quoteReply == null) {
                throw new IllegalArgumentException("quoteReply can not be null when currentReply is reply to quote");
            }

            var repliedSpec = isQuoteReply ? quoteReply.getSpec() : comment.getSpec();
            if (Boolean.FALSE.equals(repliedSpec.getAllowNotification())) {
                return true;
            }
            var commentOwner = repliedSpec.getOwner();

            var currentReplyOwner = currentReply.getSpec().getOwner();
            // reply to oneself do not emit reason
            return currentReplyOwner.getKind().equals(commentOwner.getKind())
                    && currentReplyOwner.getName().equals(commentOwner.getName());
        }

        @Builder
        record NewReplyReasonData(
                String commentContent,
                String commentSubjectTitle,
                String commentSubjectUrl,
                String replyUrl,
                boolean isQuoteReply,
                String quoteContent,
                String commentName,
                String replier,
                String content,
                String replyName,
                String replyOwner,
                String repliedOwner) {}
    }
}
