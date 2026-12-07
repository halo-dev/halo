package run.halo.app.content;

import static io.swagger.v3.oas.annotations.media.Schema.RequiredMode.REQUIRED;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Single page counts grouped by console publish status.
 *
 * @param all total number of single pages matching the filters
 * @param published number of published single pages matching the filters
 * @param draft number of draft single pages matching the filters
 */
@Schema(description = "Single page counts grouped by console publish status.")
public record SinglePageStatusCounts(
        @Schema(description = "Total number of single pages matching the filters.", requiredMode = REQUIRED)
        long all,

        @Schema(description = "Number of published single pages matching the filters.", requiredMode = REQUIRED)
        long published,

        @Schema(description = "Number of draft single pages matching the filters.", requiredMode = REQUIRED)
        long draft) {}
