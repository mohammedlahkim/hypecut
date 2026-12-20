package com.hypecut.clip;

import com.hypecut.shared.error.BadRequestException;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * The videos the user put in the videos folder: the ONLY files HYPECUT is allowed to read.
 * <p>
 * Security: the API receives a file NAME, never a path. {@link #resolve} refuses anything that would
 * escape the folder (e.g. "../../Windows/secret.mp4" — a "path traversal" attack).
 */
@Component
public class VideoLibrary {

    private static final Set<String> VIDEO_EXTENSIONS = Set.of("mp4", "mkv", "mov", "webm", "flv", "ts", "m4v");

    private final Path folder;
    private final boolean enabled;

    public VideoLibrary(ClipProperties properties) {
        this.enabled = !properties.videosDir().isBlank();
        this.folder = properties.videosPath();
    }

    /**
     * @param recordedAt when the recording started, guessed from an OBS-style file name
     *                   ("2026-12-16 19-00-00.mkv"), or null when the name does not say it
     */
    public record VideoFile(String name, long sizeBytes, Instant recordedAt) {
    }

    // OBS default file name: "%CCYY-%MM-%DD %hh-%mm-%ss" (also accepts "_" or "T" between date and time)
    private static final Pattern OBS_TIMESTAMP =
            Pattern.compile("(\\d{4})-(\\d{2})-(\\d{2})[ _T](\\d{2})-(\\d{2})-(\\d{2})");

    /**
     * False on a server (empty videos-dir): the folder is shared by everyone who uses this backend,
     * which is only right when that is one person on their own computer.
     */
    public boolean enabled() {
        return enabled;
    }

    public List<VideoFile> list() {
        if (!enabled || !Files.isDirectory(folder)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(folder)) {
            return files.filter(Files::isRegularFile)
                    .filter(VideoLibrary::isVideo)
                    .sorted(Comparator.comparing(path -> path.getFileName().toString().toLowerCase(Locale.ROOT)))
                    .map(path -> new VideoFile(path.getFileName().toString(), size(path), guessRecordedAt(path.getFileName().toString())))
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** A file written to less than this long ago is a recording still in progress. */
    static final Duration STILL_WRITING = Duration.ofMinutes(2);

    /**
     * The recording OBS was writing at {@code moment}: an OBS-named video that started before the moment and was
     * written to after it (or just before). With several, the one that started last. Empty when OBS is not recording.
     */
    public Optional<VideoFile> recordingInProgress(Instant moment) {
        Instant recentWrite = moment.minus(STILL_WRITING);
        return list().stream()
                .filter(video -> video.recordedAt() != null && !video.recordedAt().isAfter(moment))
                .filter(video -> lastWrite(folder.resolve(video.name())).isAfter(recentWrite))
                .max(Comparator.comparing(VideoFile::recordedAt));
    }

    private static Instant lastWrite(Path path) {
        try {
            return Files.getLastModifiedTime(path).toInstant();
        } catch (IOException e) {
            return Instant.EPOCH;
        }
    }

    /** File name → full path, only if it is a video directly inside the videos folder. */
    public Path resolve(String name) {
        if (!enabled) {
            throw new BadRequestException("Local recordings are not available here. Use the clip recorder of the stream page.");
        }
        if (name == null || name.isBlank()) {
            throw new BadRequestException("Choose a video");
        }
        Path path = folder.resolve(name).normalize();
        if (!folder.equals(path.getParent())) { // also false when there is no parent (e.g. "C:\")
            throw new BadRequestException("Invalid video name: '%s'".formatted(name)); // tried to leave the folder
        }
        if (!Files.isRegularFile(path) || !isVideo(path)) {
            throw new BadRequestException("Video '%s' not found in %s".formatted(name, folder));
        }
        return path;
    }

    public Path folder() {
        return folder;
    }

    /** The file name's date/time, read in the computer's time zone (OBS writes local time). */
    static Instant guessRecordedAt(String fileName) {
        Matcher m = OBS_TIMESTAMP.matcher(fileName);
        if (!m.find()) {
            return null;
        }
        try {
            return LocalDateTime.of(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)),
                            Integer.parseInt(m.group(4)), Integer.parseInt(m.group(5)), Integer.parseInt(m.group(6)))
                    .atZone(ZoneId.systemDefault())
                    .toInstant();
        } catch (DateTimeException e) {
            return null; // e.g. "2026-13-45": looks like a date but is not
        }
    }

    private static boolean isVideo(Path path) {
        String name = path.getFileName().toString();
        int dot = name.lastIndexOf('.');
        return dot > 0 && VIDEO_EXTENSIONS.contains(name.substring(dot + 1).toLowerCase(Locale.ROOT));
    }

    private static long size(Path path) {
        try {
            return Files.size(path);
        } catch (IOException e) {
            return 0;
        }
    }
}
