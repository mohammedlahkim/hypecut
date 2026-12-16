package com.hypecut.clip;

import jakarta.validation.Valid;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

@RestController
public class ClipController {

    private final ClipService service;

    public ClipController(ClipService service) {
        this.service = service;
    }

    /** GET /api/videos → the videos you can clip (files in the videos folder). */
    @GetMapping("/api/videos")
    public List<VideoLibrary.VideoFile> videos() {
        return service.videos();
    }

    /** POST /api/clips → 202 Accepted: "I took your request, it is being processed". Poll GET /api/clips/{id}. */
    @PostMapping("/api/clips")
    public ResponseEntity<ClipResponse> create(@Valid @RequestBody CreateClipRequest request) {
        ClipResponse clip = service.create(request);
        return ResponseEntity.accepted().location(URI.create("/api/clips/" + clip.id())).body(clip);
    }

    @GetMapping("/api/clips")
    public List<ClipResponse> list() {
        return service.list();
    }

    @GetMapping("/api/clips/{id}")
    public ClipResponse get(@PathVariable UUID id) {
        return service.get(id);
    }

    /**
     * The MP4 itself. inline = play in the page, ?download=true = save as a file.
     * Returning a Resource lets Spring answer "Range" requests: the video player can jump anywhere in the clip.
     */
    @GetMapping("/api/clips/{id}/file")
    public ResponseEntity<Resource> file(@PathVariable UUID id, @RequestParam(defaultValue = "false") boolean download) {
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
