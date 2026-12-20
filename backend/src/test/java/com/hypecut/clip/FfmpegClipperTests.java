package com.hypecut.clip;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Runs the REAL FFmpeg on a tiny generated video. Skipped (not failed) on a machine without FFmpeg.
 * FFmpeg is found through the FFMPEG_PATH environment variable, or on the PATH.
 */
class FfmpegClipperTests {

    private static final String FFMPEG = System.getenv().getOrDefault("FFMPEG_PATH", "ffmpeg");

    @TempDir
    static Path dir;

    private static Path source;

    @BeforeAll
    static void generateTestVideo() throws Exception {
        assumeTrue(run(FFMPEG, "-version").exitCode == 0, "FFmpeg is not installed");
        source = dir.resolve("source.mp4");
        // 6 seconds of FFmpeg's built-in test pattern + a beep: no real video needed.
        Result result = run(FFMPEG, "-hide_banner", "-loglevel", "error", "-y",
                "-f", "lavfi", "-i", "testsrc=duration=6:size=320x240:rate=25",
                "-f", "lavfi", "-i", "sine=frequency=440:duration=6",
                "-c:v", "libx264", "-c:a", "aac", "-shortest", source.toString());
        assertThat(result.exitCode).as(result.output).isZero();
    }

    @Test
    void cutsTheRequestedPiece() throws Exception {
        Path clip = dir.resolve("clip.mp4");

        new FfmpegClipper(new ClipProperties(FFMPEG, dir.toString(), dir.toString(), 120)).cut(source, 2.0, 3.0, clip);

        assertThat(clip).exists();
        assertThat(durationOf(clip)).isCloseTo(3.0, within(0.2));
    }

    /** What a browser records: WebM written live (no index, no duration), here with an odd size like a resized tab. */
    @Test
    void cutsARecordingSentByTheBrowser() throws Exception {
        Path webm = dir.resolve("tab.webm");
        Result made = run(FFMPEG, "-hide_banner", "-loglevel", "error", "-y",
                "-f", "lavfi", "-i", "testsrc=duration=6:size=321x241:rate=25",
                "-f", "lavfi", "-i", "sine=frequency=440:duration=6",
                "-c:v", "libvpx", "-pix_fmt", "yuv420p", "-c:a", "libopus", "-live", "1", "-shortest", webm.toString());
        assertThat(made.exitCode).as(made.output).isZero();
        Path clip = dir.resolve("tab-clip.mp4");

        clipper().cutUpload(webm, 2.0, 3.0, clip);

        assertThat(durationOf(clip)).isCloseTo(3.0, within(0.2));
    }

    /** A playlist can make FFmpeg open other files or addresses of the server: an upload must never be read as one. */
    @Test
    void neverReadsAnUploadAsAPlaylist() throws Exception {
        Path playlist = dir.resolve("evil.webm");
        java.nio.file.Files.writeString(playlist, "#EXTM3U\n#EXTINF:6,\n" + source.toUri() + "\n#EXT-X-ENDLIST\n");

        assertThatThrownBy(() -> clipper().cutUpload(playlist, 0, 1, dir.resolve("evil.mp4")))
                .isInstanceOf(FfmpegClipper.ClipFailedException.class);
    }

    private static FfmpegClipper clipper() {
        return new FfmpegClipper(new ClipProperties(FFMPEG, dir.toString(), dir.toString(), 120));
    }

    @Test
    void reportsFfmpegErrorsClearly() {
        FfmpegClipper clipper = new FfmpegClipper(new ClipProperties(FFMPEG, dir.toString(), dir.toString(), 120));

        assertThatThrownBy(() -> clipper.cut(dir.resolve("does-not-exist.mp4"), 0, 1, dir.resolve("out.mp4")))
                .isInstanceOf(FfmpegClipper.ClipFailedException.class)
                .hasMessageContaining("FFmpeg failed");
    }

    @Test
    void explainsWhenFfmpegIsMissing() {
        FfmpegClipper clipper = new FfmpegClipper(new ClipProperties("no-such-ffmpeg-binary", dir.toString(), dir.toString(), 120));

        assertThatThrownBy(() -> clipper.cut(source, 0, 1, dir.resolve("out.mp4")))
                .isInstanceOf(FfmpegClipper.ClipFailedException.class)
                .hasMessageContaining("Is it installed");
    }

    /** Asks ffprobe (installed with FFmpeg) how long the file is. */
    private static double durationOf(Path file) throws Exception {
        String ffprobe = FFMPEG.replaceAll("ffmpeg(\\.exe)?$", "ffprobe$1");
        Result result = run(ffprobe, "-v", "error", "-show_entries", "format=duration", "-of", "csv=p=0", file.toString());
        return Double.parseDouble(result.output.strip());
    }

    private record Result(int exitCode, String output) {
    }

    private static Result run(String... command) {
        try {
            Process process = new ProcessBuilder(List.of(command)).redirectErrorStream(true).start();
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            process.waitFor(1, TimeUnit.MINUTES);
            return new Result(process.exitValue(), output);
        } catch (Exception e) {
            return new Result(-1, e.getMessage());
        }
    }
}
