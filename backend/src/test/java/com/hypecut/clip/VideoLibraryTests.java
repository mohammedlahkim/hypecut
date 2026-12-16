package com.hypecut.clip;

import com.hypecut.shared.error.BadRequestException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class VideoLibraryTests {

    @TempDir
    Path root;

    private VideoLibrary library;

    @BeforeEach
    void setUp() throws IOException {
        Path videos = Files.createDirectory(root.resolve("videos"));
        Files.writeString(videos.resolve("my-stream.mp4"), "fake video");
        Files.writeString(videos.resolve("B-roll.MKV"), "fake video");
        Files.writeString(videos.resolve("notes.txt"), "not a video");
        Files.writeString(root.resolve("secret.mp4"), "outside the videos folder");
        library = new VideoLibrary(new ClipProperties("ffmpeg", videos.toString(), root.resolve("clips").toString(), 120));
    }

    @Test
    void listsOnlyVideoFilesSortedByName() {
        assertThat(library.list()).extracting(VideoLibrary.VideoFile::name).containsExactly("B-roll.MKV", "my-stream.mp4");
    }

    @Test
    void resolvesAVideoOfTheFolder() {
        assertThat(library.resolve("my-stream.mp4")).hasFileName("my-stream.mp4").exists();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "../secret.mp4",          // path traversal: leave the folder
            "..\\secret.mp4",         // same, Windows style
            "missing.mp4",            // does not exist
            "notes.txt",              // not a video
            "/",                      // the drive root
            " ",
    })
    void refusesAnythingElse(String name) {
        assertThatThrownBy(() -> library.resolve(name)).isInstanceOf(BadRequestException.class);
    }

    @Test
    void guessesTheRecordingStartFromAnObsFileName() {
        Instant expected = LocalDateTime.of(2026, 12, 16, 19, 5, 30).atZone(ZoneId.systemDefault()).toInstant();

        assertThat(VideoLibrary.guessRecordedAt("2026-12-16 19-05-30.mkv")).isEqualTo(expected);
        assertThat(VideoLibrary.guessRecordedAt("stream_2026-12-16_19-05-30.mp4")).isEqualTo(expected);
        assertThat(VideoLibrary.guessRecordedAt("my-stream.mp4")).isNull();
        assertThat(VideoLibrary.guessRecordedAt("2026-13-45 99-99-99.mp4")).isNull(); // looks like a date, is not
    }
}
