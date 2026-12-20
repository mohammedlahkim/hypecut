package com.hypecut.vertical;

import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** A first idea for the title shown at the start of the video. The user can change it. */
final class HookSuggester {

    private static final Pattern SENTENCE = Pattern.compile("[^.!?…]+[.!?…]+");

    private HookSuggester() {
    }

    /** The last short exclamation or question that was said, usually the reaction to the moment. */
    static String suggest(List<CaptionLine> lines, boolean fromHighlight) {
        String said = lines.stream().map(CaptionLine::text).collect(Collectors.joining(" "));
        String best = fromHighlight ? "Chat went wild" : "";
        var sentences = SENTENCE.matcher(said);
        while (sentences.find()) {
            String sentence = sentences.group().strip();
            long words = sentence.chars().filter(c -> c == ' ').count() + 1;
            if ((sentence.endsWith("!") || sentence.endsWith("?")) && words >= 2 && words <= 8
                    && sentence.length() <= VerticalClip.MAX_HOOK) {
                best = sentence;
            }
        }
        return best;
    }
}
