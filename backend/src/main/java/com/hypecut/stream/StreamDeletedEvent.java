package com.hypecut.stream;

import java.util.UUID;

/** Published just before a stream is deleted, so other features can clean up (stop monitoring...). */
public record StreamDeletedEvent(UUID streamId) {
}
