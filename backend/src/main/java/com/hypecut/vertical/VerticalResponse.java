package com.hypecut.vertical;

import com.hypecut.clip.ClipStatus;

import java.util.List;
import java.util.UUID;

/**
 * @param status  null when no vertical version was ever made (clips older than this feature)
 * @param fileUrl set only when READY; it changes each time the video is made again
 * @param channel true when the clip comes from a channel, so its layout can be kept for the next ones
 * @param trimEnd null = the end of the clip
 */
public record VerticalResponse(
        UUID clipId,
        ClipStatus status,
        String error,
        String note,
        VerticalLayout layout,
        String hook,
        boolean captionsOn,
        List<CaptionLine> lines,
        String fileUrl,
        boolean channel,
        double trimStart,
        Double trimEnd,
        CaptionLook look
) {

    static VerticalResponse from(VerticalClip v, boolean channel) {
        String url = v.getStatus() == ClipStatus.READY
                ? "/api/clips/%s/vertical/file?v=%s".formatted(v.getId(), Integer.toHexString(v.getOutputFile().hashCode())) : null;
        return new VerticalResponse(v.getId(), v.getStatus(), v.getError(), v.getNote(), v.getLayout(), v.getHook(),
                v.isCaptionsOn(), v.getLines(), url, channel, v.getTrim().start(), v.getTrim().end(), v.getLook());
    }
}
