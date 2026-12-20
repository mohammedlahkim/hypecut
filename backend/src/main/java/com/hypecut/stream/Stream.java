package com.hypecut.stream;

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
import java.util.Objects;
import java.util.UUID;

/**
 * A Twitch/YouTube live stream or VOD tracked by HYPECUT.
 * Mapped to the "streams" table created by Liquibase (001-create-streams-table).
 */
@Entity
@Table(name = "streams")
public class Stream {

    /** UUID v7: time-ordered, so new rows are appended at the end of the primary key index. */
    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    /** STRING, never ORDINAL: reordering the enum must not silently corrupt existing rows. */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Platform platform;

    @Enumerated(EnumType.STRING)
    @Column(name = "source_type", nullable = false, length = 10)
    private SourceType sourceType;

    @Column(name = "external_id", nullable = false, length = 100)
    private String externalId;

    @Column(length = 255)
    private String title;

    /** The account that follows this stream (users.id). Null only for streams created by the debug runner. */
    @Column(name = "owner_id", updatable = false)
    private UUID ownerId;

    /** The user's own recording of this stream (a file of the videos folder), to cut highlights from. */
    @Column(name = "recording_video")
    private String recordingVideo;

    /** Real time of the first frame of that recording: highlight time - this = position in the file. */
    @Column(name = "recording_started_at")
    private Instant recordingStartedAt;

    /** Cut each highlight automatically from the recording OBS is writing (for the user's own stream). */
    @Column(name = "obs_auto_clip", nullable = false)
    private boolean obsAutoClip;

    /** What to do by itself when the chat explodes. */
    @Enumerated(EnumType.STRING)
    @Column(name = "moment_action", nullable = false, length = 10)
    private MomentAction momentAction = MomentAction.VIDEO;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /** Required by JPA (Hibernate instantiates entities via reflection). Not for application code. */
    protected Stream() {
    }

    public Stream(Platform platform, SourceType sourceType, String externalId, String title) {
        this(null, platform, sourceType, externalId, title);
    }

    public Stream(UUID ownerId, Platform platform, SourceType sourceType, String externalId, String title) {
        this.ownerId = ownerId;
        this.platform = Objects.requireNonNull(platform, "platform");
        this.sourceType = Objects.requireNonNull(sourceType, "sourceType");
        this.externalId = Objects.requireNonNull(externalId, "externalId");
        this.title = title;
    }

    /** The only mutable field for now: identity (platform + type + externalId) never changes. */
    public void rename(String newTitle) {
        this.title = newTitle;
    }

    public void attachRecording(String video, Instant startedAt) {
        this.recordingVideo = Objects.requireNonNull(video, "video");
        this.recordingStartedAt = Objects.requireNonNull(startedAt, "startedAt");
    }

    public void setObsAutoClip(boolean enabled) {
        this.obsAutoClip = enabled;
    }

    public void setMomentAction(MomentAction action) {
        this.momentAction = Objects.requireNonNull(action, "action");
    }

    public MomentAction getMomentAction() {
        return momentAction;
    }

    public boolean isObsAutoClip() {
        return obsAutoClip;
    }

    public void detachRecording() {
        this.recordingVideo = null;
        this.recordingStartedAt = null;
    }

    public String getRecordingVideo() {
        return recordingVideo;
    }

    public Instant getRecordingStartedAt() {
        return recordingStartedAt;
    }

    public UUID getOwnerId() {
        return ownerId;
    }

    public UUID getId() {
        return id;
    }

    public Platform getPlatform() {
        return platform;
    }

    public SourceType getSourceType() {
        return sourceType;
    }

    public String getExternalId() {
        return externalId;
    }

    public String getTitle() {
        return title;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    /**
     * Identity is the database id. Two entities without an id (not yet persisted) are never equal.
     * hashCode is constant per class so it stays stable when the id gets assigned on persist,
     * otherwise an entity put in a HashSet before saving could never be found again.
     */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Stream other)) return false;
        return id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return Stream.class.hashCode();
    }

    @Override
    public String toString() {
        return "Stream{id=%s, platform=%s, sourceType=%s, externalId='%s'}"
                .formatted(id, platform, sourceType, externalId);
    }
}
