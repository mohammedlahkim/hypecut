package com.hypecut.clip;

import com.hypecut.account.AccountPrincipal;
import com.hypecut.hype.HighlightService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import com.hypecut.stream.StreamResponse;
import com.hypecut.stream.StreamService;
import jakarta.validation.Valid;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.InputStream;
import java.net.URI;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

@RestController
public class ClipController {

    private final ClipService service;
    private final VideoLibrary videos;
    private final StreamService streams;
    private final HighlightService highlights;

    public ClipController(ClipService service, VideoLibrary videos, StreamService streams, HighlightService highlights) {
        this.service = service;
        this.videos = videos;
        this.streams = streams;
        this.highlights = highlights;
    }

    /** GET /api/videos → the videos you can clip (files in the videos folder). */
    @GetMapping("/api/videos")
    public List<VideoLibrary.VideoFile> videos() {
        return service.videos();
    }

    /** POST /api/clips → 202 Accepted: "I took your request, it is being processed". Poll GET /api/clips/{id}. */
    @PostMapping("/api/clips")
    public ResponseEntity<ClipResponse> create(@AuthenticationPrincipal AccountPrincipal me,
                                               @Valid @RequestBody CreateClipRequest request) {
        ClipResponse clip = service.create(me.id(), request);
        return ResponseEntity.accepted().location(URI.create("/api/clips/" + clip.id())).body(clip);
    }

    /** GET /api/clips (all) or GET /api/clips?streamId=... (clips of that stream's highlights). */
    @GetMapping("/api/clips")
    public List<ClipResponse> list(@AuthenticationPrincipal AccountPrincipal me, @RequestParam(required = false) UUID streamId) {
        if (streamId == null) {
            return service.list(me.id());
        }
        streams.requireOwned(me.id(), streamId);
        return service.listForStream(streamId);
    }

    /** POST /api/highlights/{id}/clip → cuts that moment out of the stream's recording (202, like POST /api/clips). */
    @PostMapping("/api/highlights/{highlightId}/clip")
    public ResponseEntity<ClipResponse> clipHighlight(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID highlightId) {
        streams.requireOwned(me.id(), highlights.get(highlightId).streamId());
        ClipResponse clip = service.createForHighlight(highlightId);
        return ResponseEntity.accepted().location(URI.create("/api/clips/" + clip.id())).body(clip);
    }

    /**
     * POST /api/highlights/{id}/recording?startSeconds=12.5&durationSeconds=30, body = the WebM recorded by the browser
     * around that moment → 202, cut in the background like the other clips.
     */
    @PostMapping(value = "/api/highlights/{highlightId}/recording", consumes = "video/webm")
    public ResponseEntity<ClipResponse> clipRecording(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID highlightId,
                                                      @RequestParam double startSeconds, @RequestParam double durationSeconds,
                                                      InputStream body) {
        streams.requireOwned(me.id(), highlights.get(highlightId).streamId());
        ClipResponse clip = service.createFromUpload(highlightId, body, startSeconds, durationSeconds);
        return ResponseEntity.accepted().location(URI.create("/api/clips/" + clip.id())).body(clip);
    }

    @DeleteMapping("/api/clips/{id}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id) {
        service.requireOwned(me.id(), id);
        service.delete(id);
        return ResponseEntity.noContent().build();
    }

    /** PUT /api/streams/{id}/recording → "this video file is my recording of this stream, it started at...". */
    @PutMapping("/api/streams/{streamId}/recording")
    public StreamResponse attachRecording(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID streamId,
                                          @Valid @RequestBody RecordingRequest request) {
        streams.requireOwned(me.id(), streamId);
        videos.resolve(request.video()); // 400 if not a video of the folder
        return streams.attachRecording(streamId, request.video(), request.startedAt());
    }

    @DeleteMapping("/api/streams/{streamId}/recording")
    public StreamResponse detachRecording(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID streamId) {
        streams.requireOwned(me.id(), streamId);
        return streams.detachRecording(streamId);
    }

    @GetMapping("/api/clips/{id}")
    public ClipResponse get(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id) {
        service.requireOwned(me.id(), id);
        return service.get(id);
    }

    /**
     * The MP4 itself. inline = play in the page, ?download=true = save as a file.
     * Returning a Resource lets Spring answer "Range" requests: the video player can jump anywhere in the clip.
     */
    @GetMapping("/api/clips/{id}/file")
    public ResponseEntity<Resource> file(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID id,
                                         @RequestParam(defaultValue = "false") boolean download) {
        service.requireOwned(me.id(), id);
        Path file = service.file(id);
        ContentDisposition disposition = (download ? ContentDisposition.attachment() : ContentDisposition.inline())
                .filename("hypecut-" + id + ".mp4")
                .build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType("video/mp4"))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(new FileSystemResource(file));
    }
}
