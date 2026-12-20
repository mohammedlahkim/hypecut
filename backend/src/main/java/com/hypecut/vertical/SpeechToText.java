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
import java.util.List;
import java.util.regex.Pattern;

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
    /** "[Music]", "(applause)", "♪": sounds, not words. */
    private static final Pattern SOUND = Pattern.compile("\\[[^]]*]|\\([^)]*\\)|\\*[^*]*\\*|[♪♫]");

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
                    "-af", "whisper=model=%s:language=auto:queue=30:max_len=%d:use_gpu=false:destination=-:format=json"
                            .formatted(model.getFileName(), MAX_LETTERS),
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

    static List<CaptionLine> parse(String output) {
        List<CaptionLine> lines = new ArrayList<>();
        output.lines().forEach(raw -> {
            var match = LINE.matcher(raw.strip());
            if (!match.matches()) {
                return;
            }
            String text = SOUND.matcher(match.group(3).replace("\\\"", "\"").replace("\\\\", "\\"))
                    .replaceAll("").replaceAll("\\s+", " ").strip();
            if (text.isEmpty()) {
                return;
            }
            double start = Long.parseLong(match.group(1)) / 1000.0;
            double end = Long.parseLong(match.group(2)) / 1000.0;
            CaptionLine last = lines.isEmpty() ? null : lines.getLast();
            if (last != null && end - start < TOO_SHORT && start - last.end() < 0.1) {
                lines.set(lines.size() - 1, new CaptionLine(last.start(), end, last.text() + " " + text));
            } else {
                lines.add(new CaptionLine(start, end, text));
            }
        });
        return lines;
    }
}
