package com.hypecut.clip;

import java.time.Instant;
import java.util.UUID;

/** What the API exposes about a clip. fileUrl is set only when the clip is READY. */
public record ClipResponse(
        UUID id,
        UUID highlightId,
        String sourceVideo,
        double startSeconds,
        double durationSeconds,
        ClipStatus status,
        String error,
        Instant createdAt,
        String fileUrl
) {

    static ClipResponse from(Clip clip) {
        return new ClipResponse(clip.getId(), clip.getHighlightId(), clip.getSourceVideo(), clip.getStartSeconds(), clip.getDurationSeconds(),
                clip.getStatus(), clip.getError(), clip.getCreatedAt(),
                clip.getStatus() == ClipStatus.READY ? "/api/clips/" + clip.getId() + "/file" : null);
    }
}
