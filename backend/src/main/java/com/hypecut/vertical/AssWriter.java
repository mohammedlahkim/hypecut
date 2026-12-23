package com.hypecut.vertical;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Writes the captions and the hook as an ASS file, the subtitle format FFmpeg can draw with a style. */
final class AssWriter {

    static final double HOOK_SECONDS = 5;

    private AssWriter() {
    }

    static String write(List<CaptionLine> lines, String hook, VerticalLayout.Mode mode, double duration, CaptionLook look) {
        // top of the picture, or where the camera meets the game so that it does not hide the face
        int hookTop = mode == VerticalLayout.Mode.FACECAM ? 590 : 230;
        // from the bottom (alignment 2) or from the top (alignment 8)
        String place = look.position() == CaptionLook.Position.BOTTOM ? "2,90,90,470" : "8,90,90," + captionTop(look, hook, mode, hookTop);
        StringBuilder ass = new StringBuilder("""
                [Script Info]
                ScriptType: v4.00+
                PlayResX: 1080
                PlayResY: 1920
                WrapStyle: 0

                [V4+ Styles]
                Format: Name, Fontname, Fontsize, PrimaryColour, OutlineColour, BackColour, Bold, BorderStyle, Outline, Shadow, Alignment, MarginL, MarginR, MarginV, Encoding
                Style: Caption,Arial,82,&H00FFFFFF,&H00000000,&H00000000,-1,1,7,0,%1$s,1
                Style: Pop,Arial,88,&H00FFFFFF,&H00000000,&H00000000,-1,1,9,0,%1$s,1
                Style: Box,Arial,82,&H00FFFFFF,&H00%2$s,&H00%2$s,-1,3,12,0,%1$s,1
                Style: Hook,Arial,70,&H00101010,&H00FFFFFF,&H00FFFFFF,-1,3,20,0,8,110,110,%3$d,1

                [Events]
                Format: Layer, Start, End, Style, Text
                """.formatted(place, look.color().bgr, hookTop));
        if (!hook.isBlank()) {
            event(ass, 0, 0, Math.min(HOOK_SECONDS, duration), "Hook", plain(hook));
        }
        for (CaptionLine line : lines) {
            double end = Math.min(line.end(), duration);
            if (line.text().isBlank() || line.start() >= end) {
                continue;
            }
            if (look.style() == CaptionLook.Style.CLASSIC) {
                event(ass, 0, line.start(), end, "Caption", plain(line.text()));
            } else {
                animate(ass, line, end, look);
            }
        }
        return ass.toString();
    }

    /** Below the hook, whose height is guessed from its length (about 20 letters per line). Same in caption-look.ts. */
    private static int captionTop(CaptionLook look, String hook, VerticalLayout.Mode mode, int hookTop) {
        if (look.position() == CaptionLook.Position.MIDDLE) {
            return mode == VerticalLayout.Mode.FACECAM ? 1130 : 890;
        }
        int hookLines = (hook.strip().length() + 19) / 20;
        return hookTop + (hookLines == 0 ? 0 : hookLines * 80 + 60);
    }

    /** The whole line again for each word, with that word lit until the next one. */
    private static void animate(StringBuilder ass, CaptionLine line, double end, CaptionLook look) {
        List<String> words = line.tokens().stream().map(AssWriter::plain).toList();
        List<Double> starts = line.wordStarts();
        for (int i = 0; i < words.size(); i++) {
            double from = starts.get(i);
            double to = i == words.size() - 1 ? end : Math.min(end, starts.get(i + 1));
            if (time(from).equals(time(to)) || from >= to) {
                continue;
            }
            if (look.style() == CaptionLook.Style.POP) {
                event(ass, 0, from, to, "Pop", lit(words.stream().map(word -> word.toUpperCase(Locale.ROOT)).toList(), i,
                        "{\\1c&H" + look.color().bgr + "&\\fscx108\\fscy108}", "{\\1c&HFFFFFF&\\fscx100\\fscy100}"));
            } else {
                // two layers at the same place: only the box of the word, then the words
                event(ass, 1, from, to, "Box", "{\\alpha&HFF&}" + lit(words, i, "{\\3a&H00&}", "{\\3a&HFF&}"));
                event(ass, 2, from, to, "Caption", lit(words, i,
                        "{\\bord0\\1c&H" + (look.color().light ? "101010" : "FFFFFF") + "&}", "{\\bord7\\1c&HFFFFFF&}"));
            }
        }
    }

    private static String lit(List<String> words, int index, String on, String off) {
        List<String> all = new ArrayList<>(words);
        all.set(index, on + words.get(index) + off);
        return String.join(" ", all);
    }

    private static void event(StringBuilder ass, int layer, double start, double end, String style, String text) {
        ass.append("Dialogue: %d,%s,%s,%s,%s\n".formatted(layer, time(start), time(end), style, text));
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
