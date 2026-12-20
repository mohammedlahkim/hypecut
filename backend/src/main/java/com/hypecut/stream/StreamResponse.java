package com.hypecut.stream;

import java.time.Instant;
import java.util.UUID;

/** What the API exposes about a stream. Decoupled from the entity so the DB model can evolve freely. */
public record StreamResponse(
        UUID id,
        Platform platform,
        SourceType sourceType,
        String externalId,
        String title,
        Instant createdAt,
        Instant updatedAt,
        String recordingVideo,
        Instant recordingStartedAt,
        boolean obsAutoClip,    // highlights are cut automatically from the OBS recording
        MomentAction momentAction // what to do by itself when the chat explodes
) {

    static StreamResponse from(Stream stream) {
        return new StreamResponse(
                stream.getId(),
                stream.getPlatform(),
                stream.getSourceType(),
                stream.getExternalId(),
                stream.getTitle(),
                stream.getCreatedAt(),
                stream.getUpdatedAt(),
                stream.getRecordingVideo(),
                stream.getRecordingStartedAt(),
                stream.isObsAutoClip(),
                stream.getMomentAction());
    }
}
