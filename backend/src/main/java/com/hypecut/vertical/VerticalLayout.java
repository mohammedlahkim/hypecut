package com.hypecut.vertical;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

/**
 * How a wide picture becomes a vertical one. Positions are fractions of the picture (0 = left or top, 1 = right or
 * bottom), so the same layout works for any video size.
 *
 * @param cropX    where the part of the game that is kept sits: 0 = far left, 0.5 = centre, 1 = far right
 * @param camX     left edge of the camera (FACECAM only, like the two others)
 * @param camY     top edge of the camera
 * @param camWidth width of the camera; its height follows, since the camera area always has the same shape
 */
@Embeddable
public record VerticalLayout(
        @NotNull @Enumerated(EnumType.STRING) @Column(name = "layout_mode", nullable = false, length = 20) Mode mode,
        @DecimalMin("0") @DecimalMax("1") @Column(name = "crop_x", nullable = false) double cropX,
        @DecimalMin("0") @DecimalMax("1") @Column(name = "cam_x", nullable = false) double camX,
        @DecimalMin("0") @DecimalMax("1") @Column(name = "cam_y", nullable = false) double camY,
        @DecimalMin("0.05") @DecimalMax("1") @Column(name = "cam_width", nullable = false) double camWidth
) {

    public enum Mode {
        /** One vertical window of the picture. */
        CROP,
        /** The camera on top, the game below. */
        FACECAM
    }

    static final VerticalLayout DEFAULT = new VerticalLayout(Mode.CROP, 0.5, 0, 0, 0.25);
}
