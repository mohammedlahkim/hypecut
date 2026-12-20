package com.hypecut.vertical;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** A few words shown on the video, from start to end (seconds in the clip). */
public record CaptionLine(
        @DecimalMin("0") double start,
        @DecimalMin("0") double end,
        @NotNull @Size(max = 200) String text
) {
}
