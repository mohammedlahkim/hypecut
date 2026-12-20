package com.hypecut.vertical;

import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.UUID;

/** The layout the user chose for every next clip of a channel (the camera is always at the same place). */
@Entity
@Table(name = "stream_layouts")
class StreamLayout {

    @Id
    @Column(name = "stream_id")
    private UUID streamId;

    @Embedded
    private VerticalLayout layout;

    protected StreamLayout() {
    }

    StreamLayout(UUID streamId, VerticalLayout layout) {
        this.streamId = streamId;
        this.layout = layout;
    }

    VerticalLayout getLayout() {
        return layout;
    }
}
