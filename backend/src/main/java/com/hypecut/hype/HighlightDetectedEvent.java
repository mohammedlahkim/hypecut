package com.hypecut.hype;

import java.util.UUID;

/**
 * Published when a highlight has been saved. Features that react to it (e.g. creating a Twitch clip)
 * listen to this event: the hype package does not need to know them.
 */
public record HighlightDetectedEvent(UUID highlightId, UUID streamId) {
}
