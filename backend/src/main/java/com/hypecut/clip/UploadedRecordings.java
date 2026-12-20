package com.hypecut.clip;

import com.hypecut.shared.error.BadRequestException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * The short recordings sent by the clip recorder of the browser, kept only until FFmpeg has cut the clip.
 * The file name is chosen here, never by the browser.
 */
@Component
class UploadedRecordings {

    private static final Logger log = LoggerFactory.getLogger(UploadedRecordings.class);

    /** About 80 s of tab at 6 Mbit/s is 60 MB: more than this is not a moment, and would fill the disk. */
    static final long MAX_BYTES = 200L * 1024 * 1024;

    private final Path folder;

    UploadedRecordings(ClipProperties properties) {
        this.folder = properties.outputPath().resolve("uploads");
    }

    Path save(InputStream body) {
        Path file = null;
        try {
            Files.createDirectories(folder);
            file = Files.createTempFile(folder, "tab-", ".webm");
            long size = copy(body, file);
            if (size == 0) {
                throw new BadRequestException("The recording is empty");
            }
            if (size > MAX_BYTES) {
                throw new BadRequestException("The recording is too big (%d MB at most)".formatted(MAX_BYTES / 1024 / 1024));
            }
            return file;
        } catch (IOException e) {
            delete(file); // e.g. the browser was closed while sending
            throw new UncheckedIOException(e);
        } catch (RuntimeException e) {
            delete(file);
            throw e;
        }
    }

    /** Stops reading just after the limit: the rest is never written to disk. */
    private static long copy(InputStream body, Path file) throws IOException {
        long total = 0;
        byte[] buffer = new byte[64 * 1024];
        try (OutputStream out = Files.newOutputStream(file)) {
            int read;
            while (total <= MAX_BYTES && (read = body.read(buffer)) != -1) {
                out.write(buffer, 0, read);
                total += read;
            }
        }
        return total;
    }

    void delete(Path file) {
        if (file == null) {
            return;
        }
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            log.warn("Could not delete the uploaded recording {}: {}", file, e.getMessage());
        }
    }
}
