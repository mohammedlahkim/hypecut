package com.hypecut.vertical;

import com.hypecut.clip.ClipConfig;
import com.hypecut.clip.ClipProperties;
import com.hypecut.clip.ClipResponse;
import com.hypecut.clip.ClipService;
import com.hypecut.hype.HighlightService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

/** Makes the vertical version of one clip, on the same single thread as the cuts: one heavy job at a time. */
@Component
class VerticalWorker {

    private static final Logger log = LoggerFactory.getLogger(VerticalWorker.class);

    private final VerticalClipRepository repository;
    private final ClipService clips;
    private final HighlightService highlights;
    private final SpeechToText speech;
    private final VerticalRenderer renderer;
    private final Path outputDir;

    VerticalWorker(VerticalClipRepository repository, ClipService clips, HighlightService highlights,
                   SpeechToText speech, VerticalRenderer renderer, ClipProperties properties) {
        this.repository = repository;
        this.clips = clips;
        this.highlights = highlights;
        this.speech = speech;
        this.renderer = renderer;
        this.outputDir = properties.outputPath();
    }

    @Async(ClipConfig.CLIP_EXECUTOR)
    public void make(UUID clipId) {
        VerticalClip vertical = repository.findById(clipId).orElse(null);
        if (vertical == null) {
            return;
        }
        vertical.markProcessing();
        vertical = repository.save(vertical);
        try {
            Path source = clips.file(clipId);
            ClipResponse clip = clips.get(clipId);
            if (vertical.getLines() == null && vertical.isCaptionsOn()) {
                vertical.transcribed(speech.transcribe(source));
            }
            Trim trim = vertical.getTrim();
            List<CaptionLine> lines = vertical.getLines() == null ? List.of() : trim.apply(vertical.getLines());
            if (vertical.getHook() == null) {
                vertical.suggestHook(HookSuggester.suggest(lines, fromChat(clip)));
            }
            // a new name each time: the previous file may still be playing in the browser, and Windows locks it
            String name = "vertical-%s-%d.mp4".formatted(clipId, System.currentTimeMillis());
            renderer.render(source, vertical.getLayout(),
                    AssWriter.write(vertical.isCaptionsOn() ? lines : List.of(), vertical.getHook(),
                            vertical.getLayout().mode(), trim.length(clip.durationSeconds()), vertical.getLook()),
                    outputDir.resolve(name), trim);
            vertical.markReady(name);
            deleteFiles(clipId, name);
        } catch (RuntimeException e) {
            log.warn("Vertical version of {} failed: {}", clipId, e.getMessage());
            vertical.markFailed(e.getMessage());
        }
        repository.save(vertical);
    }

    /** The chat reacted: not a clip cut by hand, nor a "Clip now". */
    private boolean fromChat(ClipResponse clip) {
        return clip.highlightId() != null && !highlights.get(clip.highlightId()).manual();
    }

    /** Deletes the videos made for a clip, except one (null = all). One still playing is deleted the next time. */
    public void deleteFiles(UUID clipId, String except) {
        try (DirectoryStream<Path> files = Files.newDirectoryStream(outputDir, "vertical-" + clipId + "-*.mp4")) {
            for (Path file : files) {
                if (!file.getFileName().toString().equals(except)) {
                    try {
                        Files.deleteIfExists(file);
                    } catch (IOException e) {
                        log.info("Could not delete {} yet: {}", file.getFileName(), e.getMessage());
                    }
                }
            }
        } catch (IOException e) {
            log.info("Could not list the vertical clips: {}", e.getMessage());
        }
    }
}
