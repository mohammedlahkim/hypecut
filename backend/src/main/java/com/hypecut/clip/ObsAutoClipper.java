package com.hypecut.clip;

import com.hypecut.hype.HighlightDetectedEvent;
import com.hypecut.hype.HighlightResponse;
import com.hypecut.hype.HighlightService;
import com.hypecut.stream.StreamResponse;
import com.hypecut.stream.StreamService;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import java.time.Duration;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Auto-clip from OBS, for the user's own stream: when a highlight is detected on a stream with the option on,
 * cuts it out of the recording OBS is writing into the videos folder. Works for every platform.
 * <p>
 * The clip ends 5 s after the moment, so it waits {@link #DELAY} first: OBS must have written that part of the file.
 * The recording is found by its OBS file name ("2026-12-18 19-03-29.mkv" = the time it started), and linked to the
 * stream the first time, exactly as if the user had linked it by hand.
 */
@Component
class ObsAutoClipper {

    private static final Logger log = LoggerFactory.getLogger(ObsAutoClipper.class);

    /** Time between the highlight and the cut: 5 s of clip after the moment + room for OBS to flush to disk. */
    static final Duration DELAY = Duration.ofSeconds(25);

    private final StreamService streams;
    private final HighlightService highlights;
    private final VideoLibrary videos;
    private final ClipService clips;
    private final ScheduledExecutorService later = Executors.newSingleThreadScheduledExecutor(task -> {
        Thread thread = new Thread(task, "obs-auto-clip");
        thread.setDaemon(true);
        return thread;
    });

    ObsAutoClipper(StreamService streams, HighlightService highlights, VideoLibrary videos, ClipService clips) {
        this.streams = streams;
        this.highlights = highlights;
        this.videos = videos;
        this.clips = clips;
    }

    /** AFTER_COMMIT: the highlight row exists for sure. Only schedules: the hype thread never waits. */
    @TransactionalEventListener(fallbackExecution = true)
    void onHighlight(HighlightDetectedEvent event) {
        later.schedule(() -> clipNow(event), DELAY.toMillis(), TimeUnit.MILLISECONDS);
    }

    void clipNow(HighlightDetectedEvent event) {
        try {
            StreamResponse stream = streams.get(event.streamId());
            if (!stream.obsAutoClip()) {
                return;
            }
            HighlightResponse highlight = highlights.get(event.highlightId());
            if (!highlight.manual() && !stream.momentAction().clips(highlight.hypeScore())) {
                return;
            }
            Optional<VideoLibrary.VideoFile> recording = videos.recordingInProgress(highlight.detectedAt());
            if (recording.isEmpty()) {
                log.warn("No auto-clip for #{}: OBS is not recording into {} (or the file name has no date)",
                        stream.externalId(), videos.folder());
                return;
            }
            VideoLibrary.VideoFile video = recording.get();
            if (!video.name().equals(stream.recordingVideo())
                    || !Objects.equals(video.recordedAt(), stream.recordingStartedAt())) {
                streams.attachRecording(stream.id(), video.name(), video.recordedAt());
                log.info("Recording of #{} linked automatically: {}", stream.externalId(), video.name());
            }
            clips.createForHighlight(event.highlightId());
            log.info("Auto-clip of #{} started from {}", stream.externalId(), video.name());
        } catch (RuntimeException e) {
            // e.g. the stream was deleted meanwhile: never break the next highlights
            log.warn("No auto-clip for highlight {}: {}", event.highlightId(), e.getMessage());
        }
    }

    @PreDestroy
    void stop() {
        later.shutdownNow();
    }
}
