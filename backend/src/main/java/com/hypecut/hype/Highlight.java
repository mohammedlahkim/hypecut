package com.hypecut.hype;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UuidGenerator;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * A highlight saved in the "highlights" table (Liquibase 002-create-highlights-table).
 * <p>
 * We store the stream's id (a plain UUID column) rather than a JPA relation to the Stream entity:
 * a highlight never needs to load its stream, and it keeps the hype module independent of the stream entity.
 */
@Entity
@Table(name = "highlights")
public class Highlight {

    @Id
    @UuidGenerator(style = UuidGenerator.Style.VERSION_7)
    private UUID id;

    @Column(name = "stream_id", nullable = false, updatable = false)
    private UUID streamId;

    @Column(name = "detected_at", nullable = false, updatable = false)
    private Instant detectedAt;

    @Column(name = "hype_score", nullable = false, updatable = false)
    private int hypeScore;

    @Column(nullable = false, updatable = false)
    private int messages;

    @Column(name = "avg_messages", nullable = false, updatable = false)
    private double avgMessages;

    @Column(name = "unique_chatters", nullable = false, updatable = false)
    private int uniqueChatters;

    @Column(name = "avg_chatters", nullable = false, updatable = false)
    private double avgChatters;

    /** Official Twitch clip created when the highlight was detected (if Twitch is connected). */
    @Column(name = "twitch_clip_url")
    private String twitchClipUrl;

    @Column(name = "twitch_clip_error", length = 500)
    private String twitchClipError;

    /** Marked by the user with "Clip now": no score, and the video stops at the click. */
    @Column(nullable = false, updatable = false)
    private boolean manual;

    /** People who laughed or were amazed, and people who asked for a clip, in those 5 seconds. */
    @Column(nullable = false, updatable = false)
    private int reactions;

    @Column(name = "clip_calls", nullable = false, updatable = false)
    private int clipCalls;

    /** The user's opinion: thumbs up, thumbs down, or null. */
    @Column
    private Boolean good;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /** Required by JPA. */
    protected Highlight() {
    }

    /** Builds a highlight from the detector's verdict. The measures never change; only the Twitch clip is added later. */
    public Highlight(UUID streamId, HypeResult result) {
        this.streamId = Objects.requireNonNull(streamId, "streamId");
        this.detectedAt = result.at();
        this.hypeScore = result.score();
        this.messages = result.messages();
        this.avgMessages = result.avgMessages();
        this.uniqueChatters = result.uniqueChatters();
        this.avgChatters = result.avgChatters();
        this.reactions = result.reactions();
        this.clipCalls = result.clipCalls();
    }

    static Highlight manual(UUID streamId, Instant at) {
        Highlight highlight = new Highlight();
        highlight.streamId = Objects.requireNonNull(streamId, "streamId");
        highlight.detectedAt = at;
        highlight.manual = true;
        return highlight;
    }

    void rate(Boolean good) {
        this.good = good;
    }

    public Boolean getGood() {
        return good;
    }

    public int getReactions() {
        return reactions;
    }

    public int getClipCalls() {
        return clipCalls;
    }

    public boolean isManual() {
        return manual;
    }

    void attachTwitchClip(String url) {
        this.twitchClipUrl = url;
        this.twitchClipError = null;
    }

    void twitchClipFailed(String reason) {
        this.twitchClipError = reason.length() > 500 ? reason.substring(0, 500) : reason;
    }

    public String getTwitchClipUrl() {
        return twitchClipUrl;
    }

    public String getTwitchClipError() {
        return twitchClipError;
    }

    public UUID getId() {
        return id;
    }

    public UUID getStreamId() {
        return streamId;
    }

    public Instant getDetectedAt() {
        return detectedAt;
    }

    public int getHypeScore() {
        return hypeScore;
    }

    public int getMessages() {
        return messages;
    }

    public double getAvgMessages() {
        return avgMessages;
    }

    public int getUniqueChatters() {
        return uniqueChatters;
    }

    public double getAvgChatters() {
        return avgChatters;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    /** Same identity rules as Stream: the database id, never equal before being saved. */
    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Highlight other)) return false;
        return id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return Highlight.class.hashCode();
    }
}
