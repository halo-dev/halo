package run.halo.app.content;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Post counts grouped by console publish status.
 *
 * @param all total number of posts matching the filters
 * @param published number of published posts matching the filters
 * @param draft number of draft posts matching the filters
 * @param scheduled number of scheduled posts matching the filters
 */
@Schema(description = "Post counts grouped by console publish status.")
public record PostStatusCounts(
        @Schema(description = "Total number of posts matching the filters.", requiredMode = REQUIRED)
        long all,

        @Schema(description = "Number of published posts matching the filters.", requiredMode = REQUIRED)
        long published,

        @Schema(description = "Number of draft posts matching the filters.", requiredMode = REQUIRED)
        long draft,

        @Schema(description = "Number of scheduled posts matching the filters.", requiredMode = REQUIRED)
        long scheduled) {}
