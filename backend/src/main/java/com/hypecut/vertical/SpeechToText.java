package com.hypecut.vertical;

import com.hypecut.clip.ClipProperties;
import com.hypecut.clip.Ffmpeg;
import com.hypecut.clip.FfmpegClipper.ClipFailedException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Writes down what is said in a clip, with FFmpeg's "whisper" filter. Everything stays on this computer.
 * Never fails: a clip without captions is better than no clip.
 */
@Component
public class SpeechToText {

    /** @param note why there are no captions, null when the transcription worked (even if nobody speaks) */
    public record Transcript(List<CaptionLine> lines, String note) {
    }

    private static final Logger log = LoggerFactory.getLogger(SpeechToText.class);

    /** Letters per caption: what can be read at a glance on a phone. */
    private static final int MAX_LETTERS = 22;
    /** A last word shown for an instant joins the line before it. */
    private static final double TOO_SHORT = 0.4;

    private static final Pattern LINE =
            Pattern.compile("\\{\"start\":(\\d+),\"end\":(\\d+),\"text\":\"(.*)\",\"language\":\"[^\"]*\"}");
    /** "[upbeat music playing]": a sound, not words. Longer than this, the bracket was never closed. */
    private static final int MAX_SOUND_WORDS = 8;
    /** Seconds of silence that start a new caption. */
    private static final double PAUSE = 0.7;
    /** Letters: a shorter sentence ("Yeah.") shares its caption with the next one. */
    private static final int SHORT_SENTENCE = 8;
    /** A word lit for less than this only blinks. */
    private static final double MIN_WORD = 0.12;

    private final String ffmpeg;
    private final Path model;

    public SpeechToText(ClipProperties clips, CaptionProperties captions) {
        this.ffmpeg = clips.ffmpeg();
        this.model = captions.modelPath();
    }

    public Transcript transcribe(Path video) {
        if (!Files.isRegularFile(model)) {
            return new Transcript(List.of(), "No captions: the speech model is missing. Run scripts/get-caption-model.ps1 once, then save again.");
        }
        try {
            // run from the folder of the model, so that the filter finds it by its name
            String output = Ffmpeg.run(ffmpeg, model.getParent(), List.of(
                    "-i", video.toString(), "-map", "0:a:0",
                    "-af", "whisper=model=%s:language=auto:queue=30:max_len=1:use_gpu=false:destination=-:format=json"
                            .formatted(model.getFileName()) /* max_len=1: one word at a time */,
                    "-f", "null", "-"));
            return new Transcript(parse(output), null);
        } catch (ClipFailedException e) {
            if (e.getMessage().contains("matches no streams")) {
                return new Transcript(List.of(), "No captions: this clip has no sound.");
            }
            log.warn("Could not transcribe {}: {}", video.getFileName(), e.getMessage());
            return new Transcript(List.of(), "No captions: the speech could not be read. Save again to retry.");
        }
    }

    private record Word(double start, double end, String text) {
    }

    static List<CaptionLine> parse(String output) {
        List<Word> words = new ArrayList<>();
        output.lines().forEach(raw -> {
            var match = LINE.matcher(raw.strip());
            if (!match.matches()) {
                return;
            }
            String text = match.group(3).replace("\\\"", "\"").replace("\\\\", "\\").replaceAll("[♪♫]", "").strip();
            if (!text.isEmpty()) {
                words.add(new Word(Long.parseLong(match.group(1)) / 1000.0, Long.parseLong(match.group(2)) / 1000.0, text));
            }
        });
        return group(joinPunctuation(withoutSounds(words))).stream().map(SpeechToText::line).toList();
    }

    /** Removes "[upbeat music]" or "(applause)", which arrive as several words. */
    private static List<Word> withoutSounds(List<Word> words) {
        List<Word> kept = new ArrayList<>();
        for (int i = 0; i < words.size(); i++) {
            int opened = "[(*".indexOf(words.get(i).text().charAt(0));
            int last = -1;
            for (int j = i; opened >= 0 && last < 0 && j < Math.min(words.size(), i + MAX_SOUND_WORDS); j++) {
                String text = words.get(j).text();
                if (text.indexOf("])*".charAt(opened), j == i ? 1 : 0) >= 0) {
                    last = j;
                }
            }
            if (last < 0) {
                kept.add(words.get(i));
            } else {
                i = last;
            }
        }
        return kept;
    }

    /** French writes "quoi ?": the "?" is not a word to light up, and must stay on the same line. */
    private static List<Word> joinPunctuation(List<Word> words) {
        List<Word> joined = new ArrayList<>();
        for (Word word : words) {
            if (!joined.isEmpty() && word.text().codePoints().noneMatch(Character::isLetterOrDigit)) {
                Word last = joined.removeLast();
                joined.add(new Word(last.start(), word.end(), last.text() + "\u00a0" + word.text()));
            } else {
                joined.add(word);
            }
        }
        return joined;
    }

    private static List<List<Word>> group(List<Word> words) {
        List<List<Word>> lines = new ArrayList<>();
        int letters = 0;
        for (Word word : words) {
            Word last = lines.isEmpty() ? null : lines.getLast().getLast();
            boolean sameLine = last != null
                    && letters + 1 + word.text().length() <= MAX_LETTERS
                    && word.start() - last.end() < PAUSE
                    && !(letters >= SHORT_SENTENCE && last.text().matches(".*[.!?…]"));
            if (sameLine) {
                lines.getLast().add(word);
                letters += 1 + word.text().length();
            } else {
                lines.add(new ArrayList<>(List.of(word)));
                letters = word.text().length();
            }
        }
        for (int i = lines.size() - 1; i > 0; i--) {
            List<Word> line = lines.get(i);
            List<Word> before = lines.get(i - 1);
            if (line.getLast().end() - line.getFirst().start() < TOO_SHORT && line.getFirst().start() - before.getLast().end() < 0.1) {
                before.addAll(line);
                lines.remove(i);
            }
        }
        return lines;
    }

    /** Someone who speaks fast says "I" in 20 ms: each word gets a bit more, taken from its neighbours. */
    private static CaptionLine line(List<Word> words) {
        double start = words.getFirst().start();
        double end = Math.max(start, words.getLast().end());
        int n = words.size();
        double shortest = Math.min(MIN_WORD, (end - start) / n);
        double[] starts = new double[n];
        for (int i = 0; i < n; i++) {
            starts[i] = i == 0 ? start : Math.max(words.get(i).start(), starts[i - 1] + shortest);
        }
        for (int i = n - 1; i > 0; i--) {
            starts[i] = Math.min(starts[i], end - (n - i) * shortest);
        }
        return new CaptionLine(start, end, words.stream().map(Word::text).collect(Collectors.joining(" ")),
                Arrays.stream(starts).mapToObj(s -> Math.round(s * 1000) / 1000.0).toList());
    }
}
