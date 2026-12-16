package com.hypecut.clip;

import com.hypecut.shared.error.BadRequestException;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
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

    public VideoLibrary(ClipProperties properties) {
        this.folder = properties.videosPath();
    }

    public record VideoFile(String name, long sizeBytes) {
    }

    public List<VideoFile> list() {
        if (!Files.isDirectory(folder)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(folder)) {
            return files.filter(Files::isRegularFile)
                    .filter(VideoLibrary::isVideo)
                    .sorted(Comparator.comparing(path -> path.getFileName().toString().toLowerCase(Locale.ROOT)))
                    .map(path -> new VideoFile(path.getFileName().toString(), size(path)))
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** File name → full path, only if it is a video directly inside the videos folder. */
    public Path resolve(String name) {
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
