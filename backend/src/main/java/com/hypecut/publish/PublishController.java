package com.hypecut.publish;

import com.hypecut.account.AccountPrincipal;
import com.hypecut.clip.ClipService;
import com.hypecut.shared.error.BadRequestException;
import com.hypecut.shared.error.ConflictException;
import com.hypecut.vertical.VerticalService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/** Posting the vertical videos to YouTube Shorts and TikTok. Only ever when the user clicks. */
@RestController
public class PublishController {

    private static final Logger log = LoggerFactory.getLogger(PublishController.class);
    private static final List<Publication.Status> UNDER_WAY = List.of(Publication.Status.PENDING, Publication.Status.SENDING);

    private final PublishAccounts accounts;
    private final PublicationRepository repository;
    private final PublishWorker worker;
    private final ClipService clips;
    private final VerticalService verticals;
    private final PublishProperties properties;

    PublishController(PublishAccounts accounts, PublicationRepository repository, PublishWorker worker,
                      ClipService clips, VerticalService verticals, PublishProperties properties) {
        this.accounts = accounts;
        this.repository = repository;
        this.worker = worker;
        this.clips = clips;
        this.verticals = verticals;
        this.properties = properties;
    }

    /** GET /api/publish/accounts → for each platform: can it be used, is it connected. */
    @GetMapping("/api/publish/accounts")
    public List<PublishAccounts.Status> accounts(@AuthenticationPrincipal AccountPrincipal me) {
        return accounts.status(me.id());
    }

    /** Opened by "Connect YouTube": 302 to the platform's own page. */
    @GetMapping("/api/publish/{platform}/login")
    public ResponseEntity<Void> login(@AuthenticationPrincipal AccountPrincipal me, @PathVariable String platform) {
        return redirect(URI.create(accounts.startLogin(me.id(), parse(platform))));
    }

    /** The platform sends the browser back here. */
    @GetMapping("/api/publish/{platform}/callback")
    public ResponseEntity<Void> callback(@AuthenticationPrincipal AccountPrincipal me, @PathVariable String platform,
                                         @RequestParam(required = false) String code, @RequestParam(required = false) String state) {
        String result = "connected";
        try {
            if (code == null) {
                throw new BadRequestException("The connection was cancelled.");
            }
            accounts.finishLogin(me.id(), parse(platform), code, state);
        } catch (BadRequestException | Publisher.RefusedException e) {
            result = e.getMessage();
        } catch (RuntimeException e) {
            log.warn("Connecting {} failed: {}", platform, e.getMessage());
            result = "The connection failed. Try again.";
        }
        return redirect(UriComponentsBuilder.fromUriString(properties.frontendUrl()).path("/app/settings")
                .queryParam("publish", "{result}").encode().buildAndExpand(result).toUri());
    }

    @DeleteMapping("/api/publish/{platform}/connection")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void disconnect(@AuthenticationPrincipal AccountPrincipal me, @PathVariable String platform) {
        accounts.disconnect(me.id(), parse(platform));
    }

    public record PublishRequest(
            @NotNull PublishPlatform platform,
            @NotBlank @Size(max = 100) @Pattern(regexp = "[^<>]*", message = "must not contain < or >") String title,
            @Size(max = 4000) @Pattern(regexp = "[^<>]*", message = "must not contain < or >") String description,
            Publisher.Privacy privacy) {
    }

    public record PublicationResponse(UUID id, PublishPlatform platform, String status, String url, String message, Instant createdAt) {

        static PublicationResponse from(Publication p) {
            return new PublicationResponse(p.getId(), p.getPlatform(), p.getStatus().name(), p.getUrl(), p.getMessage(), p.getCreatedAt());
        }
    }

    /** POST /api/clips/{id}/publications → 202, sent in the background. Poll with GET. */
    @PostMapping("/api/clips/{clipId}/publications")
    public ResponseEntity<PublicationResponse> publish(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID clipId,
                                                       @Valid @RequestBody PublishRequest request) {
        clips.requireOwned(me.id(), clipId);
        verticals.file(clipId); // 404 or 409 when there is no vertical video to send
        if (accounts.status(me.id()).stream().noneMatch(s -> s.platform() == request.platform() && s.connected())) {
            throw new ConflictException("Connect your account first, in Settings.");
        }
        if (repository.existsByClipIdAndPlatformAndStatusIn(clipId, request.platform(), UNDER_WAY)) {
            throw new ConflictException("This video is already being sent.");
        }
        Publication publication = repository.saveAndFlush(new Publication(clipId, me.id(), request.platform(), new Publisher.Post(
                request.title().strip(), request.description() == null ? "" : request.description().strip(),
                request.privacy() == null ? Publisher.Privacy.PRIVATE : request.privacy())));
        worker.send(publication.getId());
        return ResponseEntity.accepted().body(PublicationResponse.from(publication));
    }

    @GetMapping("/api/clips/{clipId}/publications")
    public List<PublicationResponse> list(@AuthenticationPrincipal AccountPrincipal me, @PathVariable UUID clipId) {
        clips.requireOwned(me.id(), clipId);
        return repository.findByClipIdOrderByCreatedAtDesc(clipId).stream().map(PublicationResponse::from).toList();
    }

    /** Never sent again by itself after a restart: the video may have arrived just before. */
    @EventListener(ApplicationReadyEvent.class)
    void onStart() {
        for (Publication publication : repository.findByStatusIn(UNDER_WAY)) {
            publication.failed("HYPECLUTCH was stopped while sending. Check the platform before trying again.");
            repository.save(publication);
        }
    }

    private static PublishPlatform parse(String platform) {
        try {
            return PublishPlatform.valueOf(platform.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Unknown platform");
        }
    }

    private static ResponseEntity<Void> redirect(URI location) {
        return ResponseEntity.status(HttpStatus.FOUND).location(location).build();
    }
}
