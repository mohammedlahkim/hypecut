package com.hypecut.vertical;

import com.hypecut.account.AccountPrincipal;
import com.hypecut.clip.ClipService;
import jakarta.validation.Valid;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

/** The vertical (9:16) version of a clip, ready for TikTok and Shorts. */
@RestController
public class VerticalController {

    private final VerticalService service;
    private final ClipService clips;

    VerticalController(VerticalService service, ClipService clips) {
        this.service = service;
        this.clips = clips;
    }

    /** GET /api/verticals → the ids of the clips that have a vertical version; the others are still to pick. */
    @GetMapping("/api/verticals")
    public List<UUID> list(@AuthenticationPrincipal AccountPrincipal me) {
        return service.clipsWithVertical(me.id());
    }

    @GetMapping("/api/clips/{clipId}/vertical")
    public VerticalResponse get(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID clipId) {
        clips.requireOwned(me.id(), clipId);
        return service.get(clipId);
    }

    /** Saves the choices and makes the video again in the background (202). Poll with GET. */
    @PutMapping("/api/clips/{clipId}/vertical")
    public ResponseEntity<VerticalResponse> save(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID clipId,
                                                 @Valid @RequestBody VerticalRequest request) {
        clips.requireOwned(me.id(), clipId);
        return ResponseEntity.accepted().body(service.save(clipId, request));
    }

    @GetMapping("/api/clips/{clipId}/vertical/file")
    public ResponseEntity<Resource> file(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID clipId,
                                         @RequestParam(defaultValue = "false") boolean download) {
        clips.requireOwned(me.id(), clipId);
        Resource file = new FileSystemResource(service.file(clipId));
        ContentDisposition disposition = (download ? ContentDisposition.attachment() : ContentDisposition.inline())
                .filename("hypeclutch-vertical-" + clipId + ".mp4").build();
        return ResponseEntity.ok().contentType(MediaType.parseMediaType("video/mp4"))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString()).body(file);
    }
}
