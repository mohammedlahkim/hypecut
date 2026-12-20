package com.hypecut.publish;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.UUID;

/** One vertical video sent (or being sent) to a platform. */
@Entity
@Table(name = "publications")
class Publication {

    enum Status {
        PENDING, SENDING, DONE, FAILED
    }

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "clip_id", nullable = false, updatable = false)
    private UUID clipId;

    @Column(name = "owner_id", nullable = false, updatable = false)
    private UUID ownerId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 20)
    private PublishPlatform platform;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status = Status.PENDING;

    @Column(nullable = false, updatable = false, length = 100)
    private String title;

    @Column(nullable = false, updatable = false, columnDefinition = "text")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false, length = 20)
    private Publisher.Privacy privacy;

    @Column(length = 300)
    private String url;

    /** What is left to do, or why it failed. */
    @Column(length = 500)
    private String message;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Publication() {
    }

    Publication(UUID clipId, UUID ownerId, PublishPlatform platform, Publisher.Post post) {
        this.clipId = clipId;
        this.ownerId = ownerId;
        this.platform = platform;
        this.title = post.title();
        this.description = post.description();
        this.privacy = post.privacy();
    }

    void sending() {
        status = Status.SENDING;
    }

    void done(Publisher.Sent sent) {
        status = Status.DONE;
        url = sent.url();
        message = cut(sent.note());
    }

    void failed(String reason) {
        status = Status.FAILED;
        message = cut(reason);
    }

    private static String cut(String text) {
        return text == null || text.length() <= 500 ? text : text.substring(0, 500);
    }

    Publisher.Post post() {
        return new Publisher.Post(title, description, privacy);
    }

    UUID getId() {
        return id;
    }

    UUID getClipId() {
        return clipId;
    }

    UUID getOwnerId() {
        return ownerId;
    }

    PublishPlatform getPlatform() {
        return platform;
    }

    Status getStatus() {
        return status;
    }

    String getUrl() {
        return url;
    }

    String getMessage() {
        return message;
    }

    Instant getCreatedAt() {
        return createdAt;
    }
}
