package com.hypecut.clip;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.UUID;

/** A clip job and its result. Mapped to the "clips" table (Liquibase 004). */
@Entity
@Table(name = "clips")
public class Clip {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "source_video", nullable = false, updatable = false)
    private String sourceVideo;

    @Column(name = "start_seconds", nullable = false, updatable = false)
    private double startSeconds;

    @Column(name = "duration_seconds", nullable = false, updatable = false)
    private double durationSeconds;

    /** The account the clip belongs to (users.id). */
    @Column(name = "owner_id", updatable = false)
    private UUID ownerId;

    /** The highlight this clip was cut for (null for a clip made by hand). */
    @Column(name = "highlight_id", updatable = false)
    private UUID highlightId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ClipStatus status;

    @Column(name = "output_file")
    private String outputFile;

    @Column(length = 1000)
    private String error;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected Clip() {
    }

    public Clip(UUID ownerId, String sourceVideo, double startSeconds, double durationSeconds) {
        this(ownerId, sourceVideo, startSeconds, durationSeconds, null);
    }

    public Clip(UUID ownerId, String sourceVideo, double startSeconds, double durationSeconds, UUID highlightId) {
        this.ownerId = ownerId;
        this.highlightId = highlightId;
        this.sourceVideo = sourceVideo;
        this.startSeconds = startSeconds;
        this.durationSeconds = durationSeconds;
        this.status = ClipStatus.PENDING;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    // ---- state changes: the only way to modify a clip ----

    void markProcessing() {
        status = ClipStatus.PROCESSING;
    }

    void markReady(String outputFile) {
        this.status = ClipStatus.READY;
        this.outputFile = outputFile;
    }

    void markFailed(String reason) {
        this.status = ClipStatus.FAILED;
        this.error = reason.length() > 1000 ? reason.substring(0, 1000) : reason;
    }

    public UUID getId() {
        return id;
    }

    public UUID getHighlightId() {
        return highlightId;
    }

    public String getSourceVideo() {
        return sourceVideo;
    }

    public double getStartSeconds() {
        return startSeconds;
    }

    public double getDurationSeconds() {
        return durationSeconds;
    }

    public ClipStatus getStatus() {
        return status;
    }

    public String getOutputFile() {
        return outputFile;
    }

    public String getError() {
        return error;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Clip other)) return false;
        return id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return Clip.class.hashCode();
    }
}
