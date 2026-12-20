package com.hypecut.hype;

import com.hypecut.stream.StreamService;
import com.hypecut.shared.error.NotFoundException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
public class HighlightService {

    private final HighlightRepository repository;
    private final StreamService streamService;
    private final ApplicationEventPublisher events;

    public HighlightService(HighlightRepository repository, StreamService streamService, ApplicationEventPublisher events) {
        this.repository = repository;
        this.streamService = streamService;
        this.events = events;
    }

    /** Saves a highlight detected in the chat of a monitored stream. */
    @Transactional
    public HighlightResponse record(HypeResult result) {
        return record(new Highlight(result.streamId(), result));
    }

    /** Saves a moment the user pointed at ("Clip now"). Clipped like the detected ones. */
    @Transactional
    public HighlightResponse recordManual(UUID streamId, Instant at) {
        return record(Highlight.manual(streamId, at));
    }

    private HighlightResponse record(Highlight highlight) {
        Highlight saved = repository.save(highlight);
        events.publishEvent(new HighlightDetectedEvent(saved.getId(), saved.getStreamId())); // delivered after commit
        return HighlightResponse.from(saved);
    }

    /** Highlights of a stream in time order. 404 if the stream does not exist. */
    public List<HighlightResponse> listForStream(UUID streamId) {
        streamService.get(streamId); // throws NotFoundException → 404 for an unknown stream
        return repository.findByStreamIdOrderByDetectedAtAsc(streamId).stream()
                .map(HighlightResponse::from)
                .toList();
    }

    public HighlightResponse get(UUID id) {
        return HighlightResponse.from(find(id));
    }

    /** Thumbs up, thumbs down, or null to take it back. */
    @Transactional
    public HighlightResponse rate(UUID id, Boolean good) {
        Highlight highlight = find(id);
        highlight.rate(good);
        repository.saveAndFlush(highlight);
        return HighlightResponse.from(highlight);
    }

    @Transactional
    public void attachTwitchClip(UUID id, String url) {
        find(id).attachTwitchClip(url);
    }

    @Transactional
    public void twitchClipFailed(UUID id, String reason) {
        find(id).twitchClipFailed(reason);
    }

    private Highlight find(UUID id) {
        return repository.findById(id).orElseThrow(() -> new NotFoundException("Highlight %s not found".formatted(id)));
    }
}
