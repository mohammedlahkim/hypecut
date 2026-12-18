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
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.time.format.DateTimeFormatter;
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

    // ---------- the OBS recording in progress (auto-clip) ----------

    private static final DateTimeFormatter OBS_NAME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH-mm-ss");

    /** An OBS-style file: named after its start (local time), last written at {@code lastWrite}. */
    private String obsFile(Instant startedAt, Instant lastWrite) throws IOException {
        String name = LocalDateTime.ofInstant(startedAt, ZoneId.systemDefault()).format(OBS_NAME) + ".mkv";
        Path file = library.folder().resolve(name);
        Files.writeString(file, "fake recording");
        Files.setLastModifiedTime(file, FileTime.from(lastWrite));
        return name;
    }

    @Test
    void findsTheObsRecordingBeingWrittenAtTheMomentOfAHighlight() throws IOException {
        Instant highlight = Instant.parse("2026-12-18T20:00:00Z");
        obsFile(highlight.minus(Duration.ofHours(3)), highlight.minus(Duration.ofHours(2))); // an old, finished recording
        String live = obsFile(highlight.minus(Duration.ofMinutes(20)), highlight.plusSeconds(15)); // still being written

        assertThat(library.recordingInProgress(highlight))
                .hasValueSatisfying(video -> {
                    assertThat(video.name()).isEqualTo(live);
                    assertThat(video.recordedAt()).isEqualTo(highlight.minus(Duration.ofMinutes(20)));
                });
    }

    @Test
    void findsNoRecordingWhenNothingIsBeingWritten() throws IOException {
        Instant highlight = Instant.parse("2026-12-18T20:00:00Z");
        obsFile(highlight.minus(Duration.ofHours(1)), highlight.minus(Duration.ofMinutes(10))); // stopped 10 min before

        assertThat(library.recordingInProgress(highlight)).isEmpty();
    }

    @Test
    void ignoresARecordingThatStartedAfterTheHighlight() throws IOException {
        Instant highlight = Instant.parse("2026-12-18T20:00:00Z");
        obsFile(highlight.plusSeconds(60), highlight.plusSeconds(90));

        assertThat(library.recordingInProgress(highlight)).isEmpty();
    }
}
