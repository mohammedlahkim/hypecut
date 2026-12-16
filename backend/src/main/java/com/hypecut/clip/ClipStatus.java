package com.hypecut.clip;

/** Life of a clip: created → FFmpeg running → done (or failed). Values must match ck_clips_status. */
public enum ClipStatus {
    PENDING,
    PROCESSING,
    READY,
    FAILED
}
