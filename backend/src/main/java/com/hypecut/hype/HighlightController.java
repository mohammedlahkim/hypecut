package com.hypecut.hype;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
public class HighlightController {

    private final HighlightService service;

    public HighlightController(HighlightService service) {
        this.service = service;
    }

    /** GET /api/streams/{streamId}/highlights → the highlights of one stream, oldest first. */
    @GetMapping("/api/streams/{streamId}/highlights")
    public List<HighlightResponse> list(@PathVariable UUID streamId) {
        return service.listForStream(streamId);
    }
}
