package com.hypecut.clip;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

/** POST /api/clips: which video, from when, for how long. */
public record CreateClipRequest(
        @NotBlank String video,
        @NotNull @PositiveOrZero Double startSeconds,
        @NotNull @Positive Double durationSeconds
) {
}
