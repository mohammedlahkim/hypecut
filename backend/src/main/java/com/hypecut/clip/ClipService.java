package com.hypecut.clip;

import com.hypecut.hype.HighlightResponse;
import com.hypecut.hype.HighlightService;
import com.hypecut.shared.error.BadRequestException;
import com.hypecut.shared.error.ConflictException;
import com.hypecut.shared.error.NotFoundException;
import com.hypecut.stream.StreamResponse;
import com.hypecut.stream.StreamService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class ClipService {

    /**
     * A highlight is detected at the END of the 5-second window where the chat exploded, and the chat reacts
     * a few seconds AFTER the action (stream delay + reading + typing). So the interesting moment is before:
     * the clip goes from 25 s before the detection to 5 s after.
     */
    static final int SECONDS_BEFORE_HIGHLIGHT = 25;
    static final int SECONDS_AFTER_HIGHLIGHT = 5;
    /** "Clip now" is pressed when the moment is over: the 30 seconds before the click. */
    static final int SECONDS_BEFORE_CLICK = 30;

    private static final Logger log = LoggerFactory.getLogger(ClipService.class);

    private final ClipRepository repository;
    private final VideoLibrary videos;
    private final ClipWorker worker;
    private final ClipProperties properties;
    private final StreamService streams;
    private final HighlightService highlights;
    private final UploadedRecordings uploads;
    private final ApplicationEventPublisher events;

    public ClipService(ClipRepository repository, VideoLibrary videos, ClipWorker worker, ClipProperties properties,
                       StreamService streams, HighlightService highlights, UploadedRecordings uploads,
                       ApplicationEventPublisher events) {
        this.repository = repository;
        this.videos = videos;
        this.worker = worker;
        this.properties = properties;
        this.streams = streams;
        this.highlights = highlights;
        this.uploads = uploads;
        this.events = events;
    }

    public List<VideoLibrary.VideoFile> videos() {
        return videos.list();
    }

    /**
     * Records the clip as PENDING and hands it to the background worker. Returns immediately.
     * Not @Transactional on purpose: saveAndFlush commits first, so the worker thread can already read the row.
     */
    public ClipResponse create(UUID ownerId, CreateClipRequest request) {
        return start(new Clip(ownerId, request.video(), request.startSeconds(), request.durationSeconds()));
    }

    /** Cuts the moment of a highlight out of the stream's recording. Asking twice returns the existing clip. */
    public ClipResponse createForHighlight(UUID highlightId) {
        HighlightResponse highlight = highlights.get(highlightId); // 404 if unknown
        var existing = existingClip(highlightId);
        if (existing.isPresent()) {
            return existing.get();
        }
        StreamResponse stream = streams.get(highlight.streamId());
        if (stream.recordingVideo() == null) {
            throw new BadRequestException("Link your recording of this stream first (video file + start time)");
        }
        // Position of the highlight inside the file = highlight time - recording start time.
        double offset = Duration.between(stream.recordingStartedAt(), highlight.detectedAt()).toMillis() / 1000.0;
        if (offset < 0) {
            throw new BadRequestException("This highlight happened before the recording started");
        }
        double start = Math.max(0, offset - (highlight.manual() ? SECONDS_BEFORE_CLICK : SECONDS_BEFORE_HIGHLIGHT));
        double end = offset + (highlight.manual() ? 0 : SECONDS_AFTER_HIGHLIGHT);
        // the clip belongs to whoever follows the stream (works the same from a click and from the OBS auto-clip)
        return start(new Clip(streams.ownerOf(stream.id()), stream.recordingVideo(), start, end - start, highlightId));
    }

    /**
     * Cuts a highlight out of the short recording the browser made of it (the clip recorder of the stream page).
     * Needs no file on this computer: it also works when HYPECLUTCH runs on a server.
     *
     * @param startSeconds where the clip starts inside the recording
     */
    public ClipResponse createFromUpload(UUID highlightId, InputStream recording, double startSeconds, double durationSeconds) {
        HighlightResponse highlight = highlights.get(highlightId); // 404 if unknown
        if (!(startSeconds >= 0) || !(durationSeconds > 0) || Double.isInfinite(startSeconds)) { // also refuses NaN
            throw new BadRequestException("startSeconds must be 0 or more and durationSeconds more than 0");
        }
        requireShortEnough(durationSeconds);
        var existing = existingClip(highlightId); // e.g. the OBS auto-clip was faster
        if (existing.isPresent()) {
            return existing.get();
        }
        StreamResponse stream = streams.get(highlight.streamId());
        String name = stream.title() == null ? stream.externalId() : stream.title();
        Path file = uploads.save(recording);
        try {
            Clip clip = repository.saveAndFlush(new Clip(streams.ownerOf(stream.id()),
                    name.length() > 255 ? name.substring(0, 255) : name, startSeconds, durationSeconds, highlightId));
            worker.processUpload(clip.getId(), file); // @Async: it deletes the file when done
            return ClipResponse.from(clip);
        } catch (RuntimeException e) {
            uploads.delete(file);
            throw e;
        }
    }

    /** The clip already made (or being made) for a highlight; a failed one can be tried again. */
    private Optional<ClipResponse> existingClip(UUID highlightId) {
        return repository.findFirstByHighlightIdOrderByCreatedAtDesc(highlightId)
                .filter(clip -> clip.getStatus() != ClipStatus.FAILED)
                .map(ClipResponse::from);
    }

    private void requireShortEnough(double durationSeconds) {
        if (durationSeconds > properties.maxDurationSeconds()) {
            throw new BadRequestException("A clip is at most %d seconds".formatted(properties.maxDurationSeconds()));
        }
    }

    public List<ClipResponse> list(UUID ownerId) {
        return repository.findByOwnerIdOrderByCreatedAtDesc(ownerId).stream().map(ClipResponse::from).toList();
    }

    /** Clips cut from the highlights of one stream. */
    public List<ClipResponse> listForStream(UUID streamId) {
        List<UUID> ids = highlights.listForStream(streamId).stream().map(HighlightResponse::id).toList();
        if (ids.isEmpty()) {
            return List.of();
        }
        return repository.findByHighlightIdInOrderByCreatedAtDesc(ids).stream().map(ClipResponse::from).toList();
    }

    /** 404 for a clip of another account, like for a clip that does not exist. */
    public void requireOwned(UUID ownerId, UUID id) {
        if (ownerId == null || !ownerId.equals(find(id).getOwnerId())) {
            throw new NotFoundException("Clip %s not found".formatted(id));
        }
    }

    public ClipResponse get(UUID id) {
        return ClipResponse.from(find(id));
    }

    /** The MP4 file of a READY clip. */
    public Path file(UUID id) {
        Clip clip = find(id);
        if (clip.getStatus() != ClipStatus.READY) {
            throw new ConflictException("Clip %s is not ready (%s)".formatted(id, clip.getStatus()));
        }
        Path file = properties.outputPath().resolve(clip.getOutputFile());
        if (!Files.isRegularFile(file)) {
            throw new NotFoundException("The file of clip %s was deleted from disk".formatted(id));
        }
        return file;
    }

    /** Deletes the clip and its file. A clip being cut right now cannot be deleted. */
    public void delete(UUID id) {
        Clip clip = find(id);
        if (clip.getStatus() == ClipStatus.PENDING || clip.getStatus() == ClipStatus.PROCESSING) {
            throw new ConflictException("Clip %s is being cut, wait until it is done".formatted(id));
        }
        events.publishEvent(new ClipEvents.Deleting(id)); // stops here if its vertical version is being made
        if (clip.getOutputFile() != null) {
            try {
                Files.deleteIfExists(properties.outputPath().resolve(clip.getOutputFile()));
            } catch (IOException e) {
                log.warn("Could not delete the file of clip {}: {}", id, e.getMessage());
            }
        }
        repository.delete(clip);
    }

    private ClipResponse start(Clip clip) {
        videos.resolve(clip.getSourceVideo()); // 400 now if the video does not exist, rather than a FAILED clip later
        requireShortEnough(clip.getDurationSeconds());
        Clip saved = repository.saveAndFlush(clip);
        worker.process(saved.getId()); // @Async: returns at once, FFmpeg runs on the clip thread
        return ClipResponse.from(saved);
    }

    private Clip find(UUID id) {
        return repository.findById(id).orElseThrow(() -> new NotFoundException("Clip %s not found".formatted(id)));
    }
}
