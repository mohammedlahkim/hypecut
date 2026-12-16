package com.hypecut.stream;

import com.hypecut.shared.error.BadRequestException;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Pure unit test of a pure function: one line per URL shape, no Spring, no mocks. */
class StreamUrlParserTests {

    @ParameterizedTest(name = "{0} → {1} {2} {3}")
    @CsvSource({
            // Twitch live
            "https://www.twitch.tv/kamet0,                     TWITCH,  LIVE, kamet0",
            "https://twitch.tv/Kamet0/,                        TWITCH,  LIVE, kamet0",
            "twitch.tv/some_channel,                           TWITCH,  LIVE, some_channel",
            "https://m.twitch.tv/kamet0?referrer=raid,         TWITCH,  LIVE, kamet0",
            // Twitch VOD
            "https://www.twitch.tv/videos/2345678901,          TWITCH,  VOD,  2345678901",
            "https://www.twitch.tv/videos/2345678901?t=1h2m3s, TWITCH,  VOD,  2345678901",
            // YouTube
            "https://www.youtube.com/watch?v=dQw4w9WgXcQ,      YOUTUBE, VOD,  dQw4w9WgXcQ",
            "https://youtube.com/watch?t=42&v=dQw4w9WgXcQ,     YOUTUBE, VOD,  dQw4w9WgXcQ",
            "https://youtu.be/dQw4w9WgXcQ?si=abc,              YOUTUBE, VOD,  dQw4w9WgXcQ",
            "https://www.youtube.com/live/dQw4w9WgXcQ,         YOUTUBE, LIVE, dQw4w9WgXcQ",
            "HTTPS://WWW.YOUTUBE.COM/watch?v=dQw4w9WgXcQ,      YOUTUBE, VOD,  dQw4w9WgXcQ",
            // Kick
            "https://kick.com/xQc,                             KICK,    LIVE, xqc",
            "kick.com/some-channel_1,                          KICK,    LIVE, some-channel_1",
            "https://kick.com/xqc/videos/1f0e9c1a-2b3c-4d5e-8f90-a1b2c3d4e5f6, KICK, VOD, 1f0e9c1a-2b3c-4d5e-8f90-a1b2c3d4e5f6",
            "https://kick.com/video/1F0E9C1A-2B3C-4D5E-8F90-A1B2C3D4E5F6,      KICK, VOD, 1f0e9c1a-2b3c-4d5e-8f90-a1b2c3d4e5f6",
    })
    void parsesSupportedUrls(String url, Platform platform, SourceType sourceType, String externalId) {
        assertThat(StreamUrlParser.parse(url))
                .isEqualTo(new StreamUrlParser.ParsedStreamUrl(platform, sourceType, externalId));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "https://dailymotion.com/someone",              // unsupported platform
            "https://kick.com/browse",                      // Kick page, not a channel
            "https://kick.com/xqc/clips/clip_123",          // Kick clip, not a stream
            "https://kick.com/video/not-a-uuid",            // malformed Kick VOD id
            "https://evil-twitch.tv/kamet0",                // look-alike host
            "https://twitch.tv/",                           // no channel
            "https://twitch.tv/directory",                  // Twitch page, not a channel
            "https://twitch.tv/kamet0/clip/SomeClip",       // clip, not a stream
            "https://twitch.tv/videos/abc",                 // non-numeric VOD id
            "https://twitch.tv/this_name_is_way_too_long_for_twitch",
            "https://www.youtube.com/@SomeChannel",         // a channel, not a video
            "https://www.youtube.com/watch?v=short",        // malformed id
            "https://www.youtube.com/watch",                // missing id
            "ftp://twitch.tv/kamet0",                       // wrong scheme
            "not a url at all",
    })
    void rejectsUnsupportedUrls(String url) {
        assertThatThrownBy(() -> StreamUrlParser.parse(url))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Unsupported stream URL");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "   ")
    void rejectsBlankInput(String url) {
        assertThatThrownBy(() -> StreamUrlParser.parse(url)).isInstanceOf(BadRequestException.class);
    }
}
