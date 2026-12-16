package com.hypecut.stream;

import jakarta.validation.Valid;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.web.PageableDefault;
import org.springframework.data.web.PagedModel;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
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
    public ResponseEntity<StreamResponse> create(@Valid @RequestBody CreateStreamRequest request) {
        StreamResponse created = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created); // 201 + Location header
    }

    @GetMapping("/{id}")
    public StreamResponse get(@PathVariable UUID id) {
        return service.get(id);
    }

    /** GET /api/streams?page=0&size=20&sort=createdAt,desc */
    @GetMapping
    public PagedModel<StreamResponse> list(
            @PageableDefault(size = 20, sort = "createdAt", direction = Sort.Direction.DESC) Pageable pageable) {
        // PagedModel gives a stable JSON shape ({content, page:{...}}) instead of serializing Spring's internal PageImpl.
        return new PagedModel<>(service.list(pageable));
    }
}
