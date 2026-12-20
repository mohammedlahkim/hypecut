package com.hypecut.stream;

import com.hypecut.account.AccountDeletingEvent;
import com.hypecut.shared.error.ConflictException;
import com.hypecut.shared.error.NotFoundException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
@Transactional(readOnly = true) // default for every method; write methods override it
public class StreamService {

    private final StreamRepository repository;
    private final ApplicationEventPublisher events;

    // Constructor injection: dependencies are explicit, final, and easy to replace with mocks in tests.
    public StreamService(StreamRepository repository, ApplicationEventPublisher events) {
        this.repository = repository;
        this.events = events;
    }

    /** Adds a stream to an account's list. The same channel can be followed by several accounts, once each. */
    @Transactional
    public StreamResponse create(UUID ownerId, CreateStreamRequest request) {
        // Fast path: a clear 409 without hitting a DB error in the common case.
        repository.findByOwnerIdAndPlatformAndSourceTypeAndExternalId(ownerId, request.platform(), request.sourceType(), request.externalId())
                .ifPresent(existing -> {
                    throw alreadyExists(request);
                });

        try {
            // saveAndFlush forces the INSERT now, so a unique-constraint violation is raised HERE
            // (where we can translate it) rather than at commit time, after this method has returned.
            Stream saved = repository.saveAndFlush(
                    new Stream(ownerId, request.platform(), request.sourceType(), request.externalId(), request.title()));
            return StreamResponse.from(saved);
        } catch (DataIntegrityViolationException e) {
            // Race condition: another request inserted the same stream between our check and our insert.
            throw new ConflictException(alreadyExists(request).getMessage(), e);
        }
    }

    /** Same as {@link #create}, but the platform, type and id are deduced from a pasted URL. */
    @Transactional
    public StreamResponse createFromUrl(UUID ownerId, CreateStreamFromUrlRequest request) {
        StreamUrlParser.ParsedStreamUrl parsed = StreamUrlParser.parse(request.url());
        return create(ownerId, new CreateStreamRequest(parsed.platform(), parsed.sourceType(), parsed.externalId(), request.title()));
    }

    /**
     * Returns the id of the stream, creating it first if it is not registered yet.
     * Used when the chat monitor finds a highlight on a channel nobody registered through the API.
     */
    @Transactional
    public UUID registerIfAbsent(Platform platform, SourceType sourceType, String externalId) {
        return repository.findByOwnerIdIsNullAndPlatformAndSourceTypeAndExternalId(platform, sourceType, externalId)
                .map(Stream::getId)
                .orElseGet(() -> repository.saveAndFlush(new Stream(platform, sourceType, externalId, null)).getId());
    }

    public StreamResponse get(UUID id) {
        return repository.findById(id)
                .map(StreamResponse::from)
                .orElseThrow(() -> new NotFoundException("Stream %s not found".formatted(id)));
    }

    public Page<StreamResponse> list(UUID ownerId, Pageable pageable) {
        return repository.findByOwnerId(ownerId, pageable).map(StreamResponse::from);
    }

    /**
     * Checks that the stream belongs to this account. Another account's stream answers 404, exactly like a
     * stream that does not exist: nobody learns which ids are in use.
     */
    public StreamResponse requireOwned(UUID ownerId, UUID id) {
        Stream stream = find(id);
        if (ownerId == null || !ownerId.equals(stream.getOwnerId())) {
            throw notFound(id);
        }
        return StreamResponse.from(stream);
    }

    /** The account following this stream, or null (unknown stream, or one nobody owns). */
    public UUID ownerOf(UUID id) {
        return repository.findById(id).map(Stream::getOwnerId).orElse(null);
    }

    /** Links the user's own recording of this stream (the video name must have been checked by the caller). */
    @Transactional
    public StreamResponse attachRecording(UUID id, String video, Instant startedAt) {
        Stream stream = find(id);
        stream.attachRecording(video, startedAt);
        return StreamResponse.from(repository.saveAndFlush(stream));
    }

    /** Turns the automatic clips from the OBS recording on or off for this stream. */
    @Transactional
    public StreamResponse setObsAutoClip(UUID id, boolean enabled) {
        Stream stream = find(id);
        stream.setObsAutoClip(enabled);
        return StreamResponse.from(repository.saveAndFlush(stream));
    }

    @Transactional
    public StreamResponse setMomentAction(UUID id, MomentAction action) {
        Stream stream = find(id);
        stream.setMomentAction(action);
        return StreamResponse.from(repository.saveAndFlush(stream));
    }

    @Transactional
    public StreamResponse detachRecording(UUID id) {
        Stream stream = find(id);
        stream.detachRecording();
        return StreamResponse.from(repository.saveAndFlush(stream));
    }

    /**
     * Deletes a stream and its highlights (database cascade). Other features react to the
     * {@link StreamDeletedEvent} (e.g. monitoring stops watching the chat) without this class knowing them.
     */
    @Transactional
    public void delete(UUID id) {
        Stream stream = find(id);
        events.publishEvent(new StreamDeletedEvent(id));
        repository.delete(stream);
    }

    @EventListener
    void onAccountDeleting(AccountDeletingEvent event) {
        repository.findByOwnerId(event.accountId(), Pageable.unpaged())
                .forEach(stream -> events.publishEvent(new StreamDeletedEvent(stream.getId()))); // stops watching their chats
    }

    private Stream find(UUID id) {
        return repository.findById(id).orElseThrow(() -> notFound(id));
    }

    private static NotFoundException notFound(UUID id) {
        return new NotFoundException("Stream %s not found".formatted(id));
    }

    private static ConflictException alreadyExists(CreateStreamRequest request) {
        return new ConflictException("%s %s stream '%s' is already registered"
                .formatted(request.platform(), request.sourceType(), request.externalId()));
    }
}
