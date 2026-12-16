package com.hypecut.stream;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Request body of POST /api/streams/from-url: the user just pastes a Twitch or YouTube link. */
public record CreateStreamFromUrlRequest(
        @NotBlank @Size(max = 2048) String url,
        @Size(max = 255) String title
) {
}
