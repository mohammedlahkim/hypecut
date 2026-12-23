package com.hypecut.vertical;

import java.util.List;

/**
 * The part of the clip that is kept, in seconds of the clip. The clip itself is never cut, so the user can change it.
 *
 * @param end null = until the end of the clip
 */
record Trim(double start, Double end) {

    static final double MIN_SECONDS = 1;

    boolean wholeClip() {
        return start == 0 && end == null;
    }

    /** How long the video is once cut. */
    double length(double clipSeconds) {
        return (end == null ? clipSeconds : end) - start;
    }

    /** The captions that are still heard, with their times counted from the new start. */
    List<CaptionLine> apply(List<CaptionLine> lines) {
        if (wholeClip()) {
            return lines;
        }
        return lines.stream()
                .filter(line -> line.end() > start && (end == null || line.start() < end))
                .map(line -> new CaptionLine(Math.max(0, line.start() - start),
                        (end == null ? line.end() : Math.min(line.end(), end)) - start, line.text(),
                        line.wordStarts().stream().map(word -> Math.max(0, word - start)).toList()))
                .toList();
    }
}
