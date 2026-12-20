package com.hypecut.clip;

import com.hypecut.clip.FfmpegClipper.ClipFailedException;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/** Starts FFmpeg, waits for it, and turns its failures into a readable {@link ClipFailedException}. */
public final class Ffmpeg {

    private static final long TIMEOUT_MINUTES = 10;

    private Ffmpeg() {
    }

    /**
     * @param folder the folder FFmpeg runs in (null = the backend's own): a filter can then open a file of that folder
     *               by its bare name, without the escaping a Windows path would need
     * @return everything FFmpeg printed
     */
    public static String run(String ffmpeg, Path folder, List<String> arguments) {
        List<String> command = new ArrayList<>(List.of(ffmpeg, "-hide_banner", "-loglevel", "error", "-nostdin", "-y"));
        command.addAll(arguments);
        Process process = null;
        try {
            process = new ProcessBuilder(command)
                    .directory(folder == null ? null : folder.toFile())
                    .redirectErrorStream(true).start();
            var stdout = process.getInputStream();
            // read on another thread: it must be read or FFmpeg blocks, and reading here would make the timeout useless
            CompletableFuture<String> output = CompletableFuture.supplyAsync(() -> {
                try {
                    return new String(stdout.readAllBytes(), StandardCharsets.UTF_8);
                } catch (IOException e) {
                    return "";
                }
            });
            if (!process.waitFor(TIMEOUT_MINUTES, TimeUnit.MINUTES)) {
                throw new ClipFailedException("FFmpeg took more than %d minutes".formatted(TIMEOUT_MINUTES));
            }
            String log = output.get(10, TimeUnit.SECONDS);
            if (process.exitValue() != 0) {
                throw new ClipFailedException("FFmpeg failed (exit %d): %s".formatted(process.exitValue(), log.strip()));
            }
            return log;
        } catch (IOException e) {
            throw new ClipFailedException("Cannot run FFmpeg ('%s'). Is it installed and on the PATH? %s"
                    .formatted(ffmpeg, e.getMessage()));
        } catch (ExecutionException | TimeoutException e) {
            throw new ClipFailedException("Cannot read the answer of FFmpeg");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ClipFailedException("Interrupted while FFmpeg was running");
        } finally {
            if (process != null) {
                process.destroyForcibly(); // does nothing when it has already ended
            }
        }
    }
}
