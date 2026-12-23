package com.hypecut.vertical;

import com.hypecut.clip.ClipEvents;
import com.hypecut.clip.ClipProperties;
import com.hypecut.clip.ClipResponse;
import com.hypecut.clip.ClipService;
import com.hypecut.clip.ClipStatus;
import com.hypecut.hype.HighlightResponse;
import com.hypecut.hype.HighlightService;
import com.hypecut.shared.error.BadRequestException;
import com.hypecut.shared.error.ConflictException;
import com.hypecut.shared.error.NotFoundException;
import com.hypecut.stream.MomentAction;
import com.hypecut.stream.StreamService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.event.EventListener;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.stereotype.Service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** The vertical version of the clips: made by itself after each cut, and made again when the user edits it. */
@Service
@EnableConfigurationProperties(CaptionProperties.class)
public class VerticalService {

    private static final Logger log = LoggerFactory.getLogger(VerticalService.class);

    private final VerticalClipRepository repository;
    private final StreamLayoutRepository layouts;
    private final VerticalWorker worker;
    private final ClipService clips;
    private final HighlightService highlights;
    private final StreamService streams;
    private final ClipProperties properties;

    VerticalService(VerticalClipRepository repository, StreamLayoutRepository layouts, VerticalWorker worker,
                    ClipService clips, HighlightService highlights, StreamService streams,
                    ClipProperties properties) {
        this.repository = repository;
        this.layouts = layouts;
        this.worker = worker;
        this.clips = clips;
        this.highlights = highlights;
        this.streams = streams;
        this.properties = properties;
    }

    @EventListener
    void onClipReady(ClipEvents.Ready event) {
        try {
            if (!keptForLater(event.clipId())) {
                start(newVertical(event.clipId(), streamOf(event.clipId())));
            }
        } catch (RuntimeException e) { // the normal clip is fine: the user can still ask for this one
            log.warn("No vertical version for clip {}: {}", event.clipId(), e.getMessage());
        }
    }

    @EventListener
    void onClipDeleting(ClipEvents.Deleting event) {
        repository.findById(event.clipId()).ifPresent(vertical -> {
            requireDone(vertical);
            worker.deleteFiles(event.clipId(), null); // the row goes with the clip
        });
    }

    /** The waiting list lives in memory: what was being made when the backend stopped will never finish. */
    @EventListener(ApplicationReadyEvent.class)
    void onStart() {
        for (VerticalClip vertical : repository.findByStatusIn(List.of(ClipStatus.PENDING, ClipStatus.PROCESSING))) {
            vertical.markFailed("HYPECLUTCH was stopped while making this video. Save again to make it.");
            repository.save(vertical);
        }
    }

    public VerticalResponse get(UUID clipId) {
        UUID stream = streamOf(clipId);
        return repository.findById(clipId)
                .map(vertical -> VerticalResponse.from(vertical, stream != null))
                .orElseGet(() -> {
                    VerticalClip next = newVertical(clipId, stream);
                    return new VerticalResponse(clipId, null, null, null, next.getLayout(), null, true, null, null, stream != null, 0, null, next.getLook());
                });
    }

    public VerticalResponse save(UUID clipId, VerticalRequest request) {
        clips.file(clipId); // 409 if the clip itself is not ready
        if (request.lines() != null && request.lines().stream().anyMatch(line -> line.end() < line.start())) {
            throw new BadRequestException("A caption must end after it starts");
        }
        Trim trim = new Trim(request.trimStart() == null ? 0 : request.trimStart(), request.trimEnd());
        requireInside(trim, clips.get(clipId).durationSeconds());
        VerticalClip vertical = repository.findById(clipId).orElseGet(() -> newVertical(clipId, streamOf(clipId)));
        if (!vertical.isNew()) {
            requireDone(vertical);
        }
        CaptionLook look = request.look() == null ? vertical.getLook() : request.look();
        UUID stream = streamOf(clipId);
        if (request.forChannel() && stream != null) {
            layouts.save(new StreamLayout(stream, request.layout(), look));
        }
        vertical.edit(request.layout(), look, request.hook() == null ? null : request.hook().strip(), request.captionsOn(), request.lines(), trim);
        if (Boolean.TRUE.equals(request.listenAgain())) {
            vertical.forgetLines();
        }
        return VerticalResponse.from(start(vertical), stream != null);
    }

    public Path file(UUID clipId) {
        VerticalClip vertical = repository.findById(clipId)
                .orElseThrow(() -> new NotFoundException("Clip %s has no vertical version".formatted(clipId)));
        if (vertical.getStatus() != ClipStatus.READY) {
            throw new ConflictException("The vertical version is not ready (%s)".formatted(vertical.getStatus()));
        }
        Path file = properties.outputPath().resolve(vertical.getOutputFile());
        if (!Files.isRegularFile(file)) {
            throw new NotFoundException("The vertical version was deleted from disk: save it again");
        }
        return file;
    }

    private VerticalClip start(VerticalClip vertical) {
        VerticalClip saved = repository.saveAndFlush(vertical);
        try {
            worker.make(saved.getId()); // @Async: returns at once
        } catch (TaskRejectedException e) {
            saved.markFailed("Too many videos are waiting. Save again in a few minutes.");
            return repository.save(saved);
        }
        return saved;
    }

    private static void requireInside(Trim trim, double clipSeconds) {
        if (trim.wholeClip()) {
            return; // even a clip shorter than the minimum
        }
        if (trim.end() != null && trim.end() > clipSeconds) {
            throw new BadRequestException("The video cannot stop after the end of the clip");
        }
        if (trim.length(clipSeconds) < Trim.MIN_SECONDS - 0.001) { // 6.1 - 5.1 is a bit less than 1 for a computer
            throw new BadRequestException("Keep at least %.0f second of the clip".formatted(Trim.MIN_SECONDS));
        }
    }

    private static void requireDone(VerticalClip vertical) {
        if (vertical.inProgress()) {
            throw new ConflictException("The vertical version is being made, wait until it is done");
        }
    }

    /** With what was kept for the channel, if anything. */
    private VerticalClip newVertical(UUID clipId, UUID streamId) {
        return (streamId == null ? Optional.<StreamLayout>empty() : layouts.findById(streamId))
                .map(kept -> new VerticalClip(clipId, kept.getLayout(), kept.getLook()))
                .orElseGet(() -> new VerticalClip(clipId, VerticalLayout.DEFAULT, CaptionLook.DEFAULT));
    }

    /** "Save it, I'll pick": the user decides which clips become a vertical video. A "Clip now" is already picked. */
    private boolean keptForLater(UUID clipId) {
        UUID highlightId = clips.get(clipId).highlightId();
        if (highlightId == null) {
            return false;
        }
        HighlightResponse highlight = highlights.get(highlightId);
        return !highlight.manual() && streams.get(highlight.streamId()).momentAction() == MomentAction.SAVE;
    }

    /** Which clips of an account have a vertical version (made, failed or being made). */
    public List<UUID> clipsWithVertical(UUID ownerId) {
        return repository.findClipIdsByOwner(ownerId);
    }

    /** The channel a clip comes from, null for a clip cut by hand. */
    private UUID streamOf(UUID clipId) {
        ClipResponse clip = clips.get(clipId);
        return clip.highlightId() == null ? null : highlights.get(clip.highlightId()).streamId();
    }
}
