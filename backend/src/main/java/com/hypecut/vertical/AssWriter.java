package com.hypecut.vertical;

import java.util.List;
import java.util.Locale;

/** Writes the captions and the hook as an ASS file, the subtitle format FFmpeg can draw with a style. */
final class AssWriter {

    static final double HOOK_SECONDS = 5;

    private AssWriter() {
    }

    static String write(List<CaptionLine> lines, String hook, VerticalLayout.Mode mode, double duration) {
        // top of the picture, or where the camera meets the game so that it does not hide the face
        int hookTop = mode == VerticalLayout.Mode.FACECAM ? 590 : 230;
        StringBuilder ass = new StringBuilder("""
                [Script Info]
                ScriptType: v4.00+
                PlayResX: 1080
                PlayResY: 1920
                WrapStyle: 0

                [V4+ Styles]
                Format: Name, Fontname, Fontsize, PrimaryColour, OutlineColour, BackColour, Bold, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding
                Style: Caption,Arial,82,&H00FFFFFF,&H00000000,&H00000000,-1,1,7,0,2,90,90,470,1
                Style: Hook,Arial,70,&H00101010,&H00FFFFFF,&H00FFFFFF,-1,3,20,0,8,110,110,%d,1

                [Events]
                Format: Layer, Start, End, Style, Text
                """.formatted(hookTop));
        if (!hook.isBlank()) {
            event(ass, "Hook", 0, Math.min(HOOK_SECONDS, duration), hook);
        }
        for (CaptionLine line : lines) {
            double end = Math.min(line.end(), duration);
            if (!line.text().isBlank() && line.start() < end) {
                event(ass, "Caption", line.start(), end, line.text());
            }
        }
        return ass.toString();
    }

    private static void event(StringBuilder ass, String style, double start, double end, String text) {
        ass.append("Dialogue: 0,%s,%s,%s,%s\n".formatted(time(start), time(end), style, plain(text)));
    }

    /** "{\pos(0,0)}" or "\N" typed by someone must be shown, not obeyed. */
    private static String plain(String text) {
        return text.strip()
                .replaceAll("[\\p{Cntrl}\\u2028\\u2029]+", " ")
                .replace("\\", "\\\u2060") // an invisible character: the backslash no longer starts a command
                .replace("{", "\\{");
    }

    private static String time(double seconds) {
        long hundredths = Math.round(seconds * 100);
        return String.format(Locale.ROOT, "%d:%02d:%02d.%02d",
                hundredths / 360_000, hundredths / 6_000 % 60, hundredths / 100 % 60, hundredths % 100);
    }
}
