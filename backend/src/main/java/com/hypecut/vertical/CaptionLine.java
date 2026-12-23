package com.hypecut.vertical;

import com.fasterxml.jackson.annotation.JsonInclude;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.ArrayList;
import java.util.List;

/**
 * A few words shown on the video, from start to end (seconds in the clip).
 *
 * @param words when each word starts to be said, null when it was not measured
 */
public record CaptionLine(
        @DecimalMin("0") double start,
        @DecimalMin("0") double end,
        @NotNull @Size(max = 200) String text,
        @JsonInclude(JsonInclude.Include.NON_NULL) @Size(max = 200) List<@NotNull Double> words
) {

    CaptionLine(double start, double end, String text) {
        this(start, end, text, null);
    }

    /** The words of the text. A space that must not be cut ("quoi\u00a0?") does not separate words. */
    List<String> tokens() {
        return List.of(text.strip().split("[ \t\r\n]+"));
    }

    /**
     * When each token starts. The measured times if the user kept the number of words, otherwise the time of the line
     * shared between them: a longer word takes longer to say.
     */
    List<Double> wordStarts() {
        List<String> tokens = tokens();
        List<Double> starts = new ArrayList<>();
        if (words != null && words.size() == tokens.size()) {
            double previous = start;
            for (double word : words) {
                previous = Math.max(previous, Math.min(word, end));
                starts.add(previous);
            }
            return starts;
        }
        double letters = tokens.stream().mapToInt(token -> token.length() + 1).sum();
        double before = 0;
        for (String token : tokens) {
            starts.add(start + (end - start) * before / letters);
            before += token.length() + 1;
        }
        return starts;
    }
}
