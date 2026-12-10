package run.halo.app.content.comment;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Comment counts grouped by console approval status.
 *
 * @param all total number of comments matching the filters
 * @param approved number of approved comments matching the filters
 * @param pending number of comments matching the filters that are pending review or have pending replies
 */
@Schema(description = "Comment counts grouped by console approval status.")
public record CommentStatusCounts(
        @Schema(description = "Total number of comments matching the filters.", requiredMode = REQUIRED)
        long all,

        @Schema(description = "Number of approved comments matching the filters.", requiredMode = REQUIRED)
        long approved,

        @Schema(
                description =
                        "Number of comments matching the filters that are pending review or have pending " + "replies.",
                requiredMode = REQUIRED)
        long pending) {}
