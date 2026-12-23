package com.hypecut.vertical;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.validation.constraints.NotNull;

/** How the captions look. The live preview of the editor (caption-look.ts) must show the same thing. */
@Embeddable
public record CaptionLook(
        @NotNull @Enumerated(EnumType.STRING) @Column(name = "caption_style", nullable = false, length = 10) Style style,
        @NotNull @Enumerated(EnumType.STRING) @Column(name = "caption_color", nullable = false, length = 10) Color color,
        @NotNull @Enumerated(EnumType.STRING) @Column(name = "caption_position", nullable = false, length = 10) Position position
) {

    public enum Style {
        /** Capitals; the spoken word is coloured and a bit bigger. */
        POP,
        /** The spoken word is on a coloured box. */
        BOX,
        /** White, nothing moves. */
        CLASSIC
    }

    public enum Color {
        GREEN("1FFFB4", true), YELLOW("0AD6FF", true), RED("4E3BFF", false), BLUE("FF9B2F", false), VIOLET("FF59A2", false);

        /** Blue, green, red: the order of ASS files. */
        final String bgr;
        /** White cannot be read on it. */
        final boolean light;

        Color(String bgr, boolean light) {
            this.bgr = bgr;
            this.light = light;
        }
    }

    public enum Position { TOP, MIDDLE, BOTTOM }

    static final CaptionLook DEFAULT = new CaptionLook(Style.POP, Color.GREEN, Position.BOTTOM);
}
