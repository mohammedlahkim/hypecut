package com.hypecut.vertical;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

/** The layout and the caption style the user chose for every next clip of a channel (the camera is always at the same place). */
@Entity
@Table(name = "stream_layouts")
class StreamLayout {

    @Id
    @Column(name = "stream_id")
    private UUID streamId;

    @Embedded
    private VerticalLayout layout;

    @Embedded
    private CaptionLook look;

    protected StreamLayout() {
    }

    StreamLayout(UUID streamId, VerticalLayout layout, CaptionLook look) {
        this.streamId = streamId;
        this.layout = layout;
        this.look = look;
    }

    VerticalLayout getLayout() {
        return layout;
    }

    CaptionLook getLook() {
        return look;
    }
}
