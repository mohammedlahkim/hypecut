package com.hypecut.stream;

/** Streaming platform a stream comes from. Values must match the ck_streams_platform DB constraint. */
public enum Platform {
    TWITCH,
    YOUTUBE,
    KICK
}
