package com.hypecut.hype;

import com.hypecut.account.AccountPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.hypecut.stream.StreamService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.UUID;

@RestController
public class HighlightController {

    private final HighlightService service;
    private final HypeLiveFeed liveFeed;
    private final StreamService streamService;
    private final HighlightTuning tuning;

    public HighlightController(HighlightService service, HypeLiveFeed liveFeed, StreamService streamService,
                               HighlightTuning tuning) {
        this.service = service;
        this.liveFeed = liveFeed;
        this.streamService = streamService;
        this.tuning = tuning;
    }

    /** GET /api/streams/{streamId}/highlights → the highlights of one stream, oldest first. */
    @GetMapping("/api/streams/{streamId}/highlights")
    public List<HighlightResponse> list(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID streamId) {
        streamService.requireOwned(me.id(), streamId); // 404 if unknown or someone else's
        return service.listForStream(streamId);
    }

    /** PUT /api/highlights/{id}/rating {"good": true} → thumbs up, false = thumbs down, null = no opinion. */
    @PutMapping("/api/highlights/{id}/rating")
    public HighlightResponse rate(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id,
                                  @RequestBody RatingRequest request) {
        UUID streamId = service.get(id).streamId();
        streamService.requireOwned(me.id(), streamId);
        HighlightResponse rated = service.rate(id, request.good());
        tuning.ratingsChanged(streamId); // after the commit: the next window reads the new ratings
        return rated;
    }

    public record RatingRequest(Boolean good) {
    }

    /** GET /api/streams/{streamId}/tuning → the score a moment needs on this stream, learned from the ratings. */
    @GetMapping("/api/streams/{streamId}/tuning")
    public HighlightTuning.Tuning tuning(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID streamId) {
        streamService.requireOwned(me.id(), streamId);
        return tuning.of(streamId);
    }

    /** GET /api/streams/{streamId}/hype/live → a never-ending stream of "hype" events, one every 5 s. */
    @GetMapping(path = "/api/streams/{streamId}/hype/live", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter live(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID streamId) {
        streamService.requireOwned(me.id(), streamId); // 404 if unknown or someone else's
        return liveFeed.subscribe(streamId);
    }

    /** GET /api/hype/live → the "hype" events of EVERY watched stream on one connection (the multi-stream wall). */
    @GetMapping(path = "/api/hype/live", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter liveAll(@AuthenticationPrincipal AccountPrincipal me) {
        return liveFeed.subscribeAll(me.id());
    }
}
