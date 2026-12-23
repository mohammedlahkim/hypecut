package com.hypecut.vertical;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * The choices made in the editor.
 *
 * @param hook       null = suggest one, "" = none
 * @param lines      null = keep the ones made from the speech
 * @param forChannel also use this layout for the next clips of the same channel
 * @param trimStart  seconds removed from the start, null = none
 * @param trimEnd    where the video stops (seconds in the clip), null = at the end of the clip
 * @param look       null = keep the one it has
 * @param listenAgain true = write the captions again from the speech: the corrections are lost
 */
public record VerticalRequest(
        @NotNull @Valid VerticalLayout layout,
        @Size(max = VerticalClip.MAX_HOOK) String hook,
        boolean captionsOn,
        @Size(max = 300) List<@NotNull @Valid CaptionLine> lines,
        boolean forChannel,
        @DecimalMin("0") Double trimStart,
        @DecimalMin("0") Double trimEnd,
        @Valid CaptionLook look,
        Boolean listenAgain
) {
}
