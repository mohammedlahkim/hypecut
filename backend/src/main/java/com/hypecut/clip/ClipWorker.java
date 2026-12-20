package com.hypecut.clip;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.function.BiConsumer;

/**
 * Runs FFmpeg for one clip, on the clip worker thread.
 * <p>
 * A separate class on purpose: @Async only works when the method is called from ANOTHER bean
 * (Spring adds the "run in background" behavior around the bean, not inside it).
 */
@Component
class ClipWorker {

    private static final Logger log = LoggerFactory.getLogger(ClipWorker.class);

    private final ClipRepository repository;
    private final VideoLibrary videos;
    private final FfmpegClipper ffmpeg;
    private final UploadedRecordings uploads;
    private final ApplicationEventPublisher events;
    private final Path outputDir;

    ClipWorker(ClipRepository repository, VideoLibrary videos, FfmpegClipper ffmpeg, UploadedRecordings uploads,
               ApplicationEventPublisher events, ClipProperties properties) {
        this.repository = repository;
        this.videos = videos;
        this.ffmpeg = ffmpeg;
        this.uploads = uploads;
        this.events = events;
        this.outputDir = properties.outputPath();
    }

    @Async(ClipConfig.CLIP_EXECUTOR)
    public void process(UUID clipId) {
        cut(clipId, (clip, output) -> ffmpeg.cut(videos.resolve(clip.getSourceVideo()),
                clip.getStartSeconds(), clip.getDurationSeconds(), output));
    }

    /** Cuts a recording sent by the browser, then deletes it whatever happened. */
    @Async(ClipConfig.CLIP_EXECUTOR)
    public void processUpload(UUID clipId, Path recording) {
        try {
            cut(clipId, (clip, output) -> ffmpeg.cutUpload(recording,
                    clip.getStartSeconds(), clip.getDurationSeconds(), output));
        } finally {
            uploads.delete(recording);
        }
    }

    private void cut(UUID clipId, BiConsumer<Clip, Path> cutter) {
        Clip clip = repository.findById(clipId).orElseThrow();
        clip.markProcessing();
        repository.save(clip); // the UI can now show "processing"

        try {
            Files.createDirectories(outputDir);
            String fileName = "clip-" + clipId + ".mp4";
            log.info("Clipping {} from {}s for {}s", clip.getSourceVideo(), clip.getStartSeconds(), clip.getDurationSeconds());
            cutter.accept(clip, outputDir.resolve(fileName));
            clip.markReady(fileName);
            log.info("Clip {} ready", clipId);
        } catch (IOException | RuntimeException e) {
            log.warn("Clip {} failed: {}", clipId, e.getMessage());
            clip.markFailed(e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
        }
        repository.save(clip);
        if (clip.getStatus() == ClipStatus.READY) {
            events.publishEvent(new ClipEvents.Ready(clipId));
        }
    }
}
