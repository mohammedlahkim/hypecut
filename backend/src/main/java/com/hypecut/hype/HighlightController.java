package com.hypecut.hype;

import com.hypecut.account.AccountPrincipal;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.hypecut.stream.StreamService;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;
import java.util.UUID;

@RestController
public class HighlightController {

    private final HighlightService service;
    private final HypeLiveFeed liveFeed;
    private final StreamService streamService;

    public HighlightController(HighlightService service, HypeLiveFeed liveFeed, StreamService streamService) {
        this.service = service;
        this.liveFeed = liveFeed;
        this.streamService = streamService;
    }

    /** GET /api/streams/{streamId}/highlights → the highlights of one stream, oldest first. */
    @GetMapping("/api/streams/{streamId}/highlights")
    public List<HighlightResponse> list(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID streamId) {
        streamService.requireOwned(me.id(), streamId); // 404 if unknown or someone else's
        return service.listForStream(streamId);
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
