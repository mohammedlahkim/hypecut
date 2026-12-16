package com.hypecut.clip;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;

/** PUT /api/streams/{id}/recording: which video of the videos folder is the recording, and when it started. */
public record RecordingRequest(@NotBlank String video, @NotNull Instant startedAt) {
}
