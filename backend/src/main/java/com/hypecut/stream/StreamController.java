package com.hypecut.stream;

import com.hypecut.account.AccountPrincipal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.UUID;

/** HTTP layer only: parse/validate input, call the service, shape the response. No business logic here. */
@RestController
@RequestMapping("/api/streams")
public class StreamController {

    private final StreamService service;

    public StreamController(StreamService service) {
        this.service = service;
    }

    @PostMapping
    public ResponseEntity<StreamResponse> create(@AuthenticationPrincipal AccountPrincipal me,
                                                 @Valid @RequestBody CreateStreamRequest request) {
        return created(service.create(me.id(), request));
    }

    /** POST /api/streams/from-url {"url":"https://twitch.tv/some_channel"} */
    @PostMapping("/from-url")
    public ResponseEntity<StreamResponse> createFromUrl(@AuthenticationPrincipal AccountPrincipal me,
                                                        @Valid @RequestBody CreateStreamFromUrlRequest request) {
        return created(service.createFromUrl(me.id(), request));
    }

    @GetMapping("/{id}")
    public StreamResponse get(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id) {
        return service.requireOwned(me.id(), id);
    }

    /** PUT /api/streams/{id}/obs-auto-clip {"enabled": true} → cut every highlight from the OBS recording. */
    @PutMapping("/{id}/obs-auto-clip")
    public StreamResponse setObsAutoClip(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id,
                                         @RequestBody ObsAutoClipRequest request) {
        service.requireOwned(me.id(), id);
        return service.setObsAutoClip(id, request.enabled());
    }

    public record ObsAutoClipRequest(boolean enabled) {
    }

    /** PUT /api/streams/{id}/moment-action {"action": "BIG"} → what to do by itself when the chat explodes. */
    @PutMapping("/{id}/moment-action")
    public StreamResponse setMomentAction(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id,
                                          @Valid @RequestBody MomentActionRequest request) {
        service.requireOwned(me.id(), id);
        return service.setMomentAction(id, request.action());
    }

    public record MomentActionRequest(@NotNull MomentAction action) {
    }

    /** DELETE /api/streams/{id} → 204. Also deletes its highlights. */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id) {
        service.requireOwned(me.id(), id);
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    /** GET /api/streams?page=0&size=20&sort=createdAt,desc */
    @GetMapping
    public PagedModel<StreamResponse> list(
            @AuthenticationPrincipal AccountPrincipal me,
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        // PagedModel gives a stable JSON shape ({content, page:{...}}) instead of serializing Spring's internal PageImpl.
        return new PagedModel<>(service.list(me.id(), pageable));
    }

    private static ResponseEntity<StreamResponse> created(StreamResponse stream) {
        // Built from the servlet context path, so it is /api/streams/{id} for both POST endpoints.
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/streams/{id}")
                .buildAndExpand(stream.id())
                .toUri();
        return ResponseEntity.created(location).body(stream); // 201 + Location header
    }
}
