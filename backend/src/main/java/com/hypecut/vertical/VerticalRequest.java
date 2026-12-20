package com.hypecut.vertical;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * The choices made in the editor.
 *
 * @param hook       null = suggest one, "" = none
 * @param lines      null = keep the ones made from the speech
 * @param forChannel also use this layout for the next clips of the same channel
 */
public record VerticalRequest(
        @NotNull @Valid VerticalLayout layout,
        @Size(max = VerticalClip.MAX_HOOK) String hook,
        boolean captionsOn,
        @Size(max = 300) List<@NotNull @Valid CaptionLine> lines,
        boolean forChannel
) {
}
