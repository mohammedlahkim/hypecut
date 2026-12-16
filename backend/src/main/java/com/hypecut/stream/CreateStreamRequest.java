package com.hypecut.stream;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Request body of POST /api/streams.
 * Sizes mirror the DB columns so invalid input is rejected with a 400 before reaching the database.
 */
public record CreateStreamRequest(
        @NotNull Platform platform,
        @NotNull SourceType sourceType,
        @NotBlank @Size(max = 100) String externalId,
        @Size(max = 255) String title
) {
}
