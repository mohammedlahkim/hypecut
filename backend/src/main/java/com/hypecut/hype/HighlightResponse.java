package com.hypecut.hype;

import java.time.Instant;
import java.util.UUID;

/** What the API exposes about a highlight. */
public record HighlightResponse(
        UUID id,
        UUID streamId,
        Instant detectedAt,
        int hypeScore,
        int messages,
        double avgMessages,
        int uniqueChatters,
        double avgChatters,
        String twitchClipUrl,
        String twitchClipError
) {

    static HighlightResponse from(Highlight highlight) {
        return new HighlightResponse(
                highlight.getId(),
                highlight.getStreamId(),
                highlight.getDetectedAt(),
                highlight.getHypeScore(),
                highlight.getMessages(),
                highlight.getAvgMessages(),
                highlight.getUniqueChatters(),
                highlight.getAvgChatters(),
                highlight.getTwitchClipUrl(),
                highlight.getTwitchClipError());
    }
}
