package com.hypecut.vertical;

import com.hypecut.clip.ClipStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Convert;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import org.springframework.data.domain.Persistable;

import java.util.List;
import java.util.UUID;

/** The vertical version of a clip: how to make it, and the result. At most one per clip, with the same id. */
@Entity
@Table(name = "vertical_clips")
public class VerticalClip implements Persistable<UUID> {

    static final int MAX_HOOK = 100;

    @Id
    @Column(name = "clip_id")
    private UUID clipId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private ClipStatus status = ClipStatus.PENDING;

    @Column(length = 1000)
    private String error;

    @Column(length = 300)
    private String note;

    @Column(name = "output_file")
    private String outputFile;

    @Embedded
    private VerticalLayout layout;

    @Embedded
    private CaptionLook look;

    @Column(length = MAX_HOOK)
    private String hook;

    @Column(name = "captions_on", nullable = false)
    private boolean captionsOn = true;

    @Convert(converter = CaptionLinesConverter.class)
    @Column(name = "caption_lines", columnDefinition = "text")
    private List<CaptionLine> lines;

    @Column(name = "trim_start", nullable = false)
    private double trimStart;

    @Column(name = "trim_end")
    private Double trimEnd;

    @Transient
    private boolean isNew = true;

    protected VerticalClip() {
    }

    VerticalClip(UUID clipId, VerticalLayout layout, CaptionLook look) {
        this.clipId = clipId;
        this.look = look;
        this.layout = layout;
    }

    /** New choices of the user: the video must be made again. */
    void edit(VerticalLayout layout, CaptionLook look, String hook, boolean captionsOn, List<CaptionLine> lines, Trim trim) {
        this.layout = layout;
        this.look = look;
        this.hook = hook;
        this.captionsOn = captionsOn;
        this.trimStart = trim.start();
        this.trimEnd = trim.end();
        if (lines != null) {
            this.lines = lines;
        }
        this.status = ClipStatus.PENDING;
        this.error = null;
    }

    /** The speech will be written down again. */
    void forgetLines() {
        lines = null;
    }

    void markProcessing() {
        status = ClipStatus.PROCESSING;
    }

    void transcribed(SpeechToText.Transcript transcript) {
        note = transcript.note();
        if (note == null) {
            lines = transcript.lines(); // otherwise still null: tried again next time
        }
    }

    void suggestHook(String hook) {
        this.hook = hook;
    }

    void markReady(String outputFile) {
        this.status = ClipStatus.READY;
        this.outputFile = outputFile;
        this.error = null;
    }

    void markFailed(String reason) {
        String text = reason == null ? "Unknown error" : reason;
        this.status = ClipStatus.FAILED;
        this.error = text.length() > 1000 ? text.substring(0, 1000) : text;
    }

    boolean inProgress() {
        return status == ClipStatus.PENDING || status == ClipStatus.PROCESSING;
    }

    /** The id is chosen by us: tells Spring Data to insert a new one without looking for it first. */
    @Override
    public boolean isNew() {
        return isNew;
    }

    @PostLoad
    @PostPersist
    void saved() {
        isNew = false;
    }

    @Override
    public UUID getId() {
        return clipId;
    }

    ClipStatus getStatus() {
        return status;
    }

    String getError() {
        return error;
    }

    String getNote() {
        return note;
    }

    String getOutputFile() {
        return outputFile;
    }

    VerticalLayout getLayout() {
        return layout;
    }

    CaptionLook getLook() {
        return look;
    }

    Trim getTrim() {
        return new Trim(trimStart, trimEnd);
    }

    String getHook() {
        return hook;
    }

    boolean isCaptionsOn() {
        return captionsOn;
    }

    List<CaptionLine> getLines() {
        return lines;
    }
}
