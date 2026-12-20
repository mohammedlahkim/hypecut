package com.hypecut.clip;

import java.util.UUID;

/** What happens to clips, for the parts of the app that build on them (the vertical version). */
public final class ClipEvents {

    /** The clip was cut: its file exists. */
    public record Ready(UUID clipId) {
    }

    /** The clip is about to be deleted. A listener that throws keeps it. */
    public record Deleting(UUID clipId) {
    }

    private ClipEvents() {
    }
}
