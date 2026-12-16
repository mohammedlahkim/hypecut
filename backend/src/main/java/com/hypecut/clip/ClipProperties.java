package com.hypecut.clip;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.nio.file.Path;

/**
 * Where FFmpeg is, where the source videos are, where clips are written (application.properties).
 * Folders are kept as text and turned into absolute paths here: a relative path like "../videos"
 * is resolved from the folder the backend was started in.
 */
@ConfigurationProperties("hypecut.clips")
public record ClipProperties(
        @DefaultValue("ffmpeg") String ffmpeg,
        @DefaultValue("../videos") String videosDir,
        @DefaultValue("../clips") String outputDir,
        @DefaultValue("120") int maxDurationSeconds
) {

    public Path videosPath() {
        return Path.of(videosDir).toAbsolutePath().normalize();
    }

    public Path outputPath() {
        return Path.of(outputDir).toAbsolutePath().normalize();
    }
}
