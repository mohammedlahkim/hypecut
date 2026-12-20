package com.hypecut.clip;

import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * Cuts a piece of a video with FFmpeg (an external program, run like a terminal command).
 * <p>
 * The command, explained:
 * <pre>
 * ffmpeg -ss 754.0            start at 12:34 (placed BEFORE -i: FFmpeg jumps there directly, fast)
 *        -i video.mp4         input file
 *        -t 30.0              keep 30 seconds
 *        -c:v libx264 -preset veryfast -crf 23   re-encode video in H.264 (plays everywhere; cut is frame-exact)
 *        -c:a aac -b:a 128k   re-encode audio in AAC
 *        -movflags +faststart put the index at the start: the browser can play before downloading everything
 *        clip.mp4             output file
 * </pre>
 * Arguments are passed as a LIST, never as one string through a shell: a file name like "a.mp4; del *"
 * stays a file name and can never become a second command (command injection).
 */
@Component
public class FfmpegClipper {

    private static final long TIMEOUT_MINUTES = 10;

    private final String ffmpeg;

    public FfmpegClipper(ClipProperties properties) {
        this.ffmpeg = properties.ffmpeg();
    }

    public void cut(Path input, double startSeconds, double durationSeconds, Path output) {
        run(input, List.of(), startSeconds, durationSeconds, output);
    }

    /**
     * Same cut, for a WebM recorded by the browser. The file comes from outside, so FFmpeg is told what it is
     * ("-f matroska" = WebM) instead of guessing: a disguised playlist could make it open other files of the server.
     */
    public void cutUpload(Path webm, double startSeconds, double durationSeconds, Path output) {
        run(webm, List.of("-protocol_whitelist", "file", "-f", "matroska"), startSeconds, durationSeconds, output);
    }

    private void run(Path input, List<String> inputOptions, double startSeconds, double durationSeconds, Path output) {
        List<String> command = new ArrayList<>(List.of(ffmpeg, "-hide_banner", "-loglevel", "error", "-y"));
        command.addAll(inputOptions);
        command.addAll(List.of(
                "-ss", seconds(startSeconds),
                "-i", input.toString(),
                "-t", seconds(durationSeconds),
                // H.264 needs an even width and height; a browser tab can be any size
                "-vf", "scale=trunc(iw/2)*2:trunc(ih/2)*2", "-pix_fmt", "yuv420p",
                "-c:v", "libx264", "-preset", "veryfast", "-crf", "23",
                "-c:a", "aac", "-b:a", "128k",
                "-movflags", "+faststart",
                output.toString()));
        try {
            Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
            String log = read(process.getInputStream()); // must be read, or FFmpeg blocks when the buffer is full
            if (!process.waitFor(TIMEOUT_MINUTES, TimeUnit.MINUTES)) {
                process.destroyForcibly();
                throw new ClipFailedException("FFmpeg took more than %d minutes".formatted(TIMEOUT_MINUTES));
            }
            if (process.exitValue() != 0) {
                throw new ClipFailedException("FFmpeg failed (exit %d): %s".formatted(process.exitValue(), log.strip()));
            }
        } catch (IOException e) {
            throw new ClipFailedException("Cannot run FFmpeg ('%s'). Is it installed and on the PATH? %s"
                    .formatted(ffmpeg, e.getMessage()));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ClipFailedException("Interrupted while FFmpeg was running");
        }
    }

    /** True if the FFmpeg program can be started (installed, and found via FFMPEG_PATH or the PATH). */
    public boolean available() {
        try {
            Process process = new ProcessBuilder(ffmpeg, "-version").redirectErrorStream(true).start();
            process.getInputStream().readAllBytes();
            return process.waitFor(10, TimeUnit.SECONDS) && process.exitValue() == 0;
        } catch (IOException e) {
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private static String seconds(double value) {
        return String.format(Locale.ROOT, "%.3f", value); // always "12.500", never "12,500" on a French Windows
    }

    private static String read(InputStream stream) throws IOException {
        return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
    }

    /** FFmpeg could not produce the clip; the message is shown to the user. */
    public static class ClipFailedException extends RuntimeException {
        public ClipFailedException(String message) {
            super(message);
        }
    }
}
