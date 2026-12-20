package com.hypecut.vertical;

import com.hypecut.clip.ClipProperties;
import com.hypecut.clip.Ffmpeg;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/** Makes the 1080×1920 video with FFmpeg: cuts the picture, stacks the camera if asked, draws the texts. */
@Component
public class VerticalRenderer {

    private final String ffmpeg;

    public VerticalRenderer(ClipProperties properties) {
        this.ffmpeg = properties.ffmpeg();
    }

    public void render(Path input, VerticalLayout layout, String ass, Path output) {
        Path folder = null;
        try {
            folder = Files.createTempDirectory("hypeclutch-vertical-");
            Files.writeString(folder.resolve("texts.ass"), ass);
            Ffmpeg.run(ffmpeg, folder, List.of(
                    "-i", input.toString(),
                    "-filter_complex", picture(layout) + ",setsar=1,ass=texts.ass,format=yuv420p[v]",
                    "-map", "[v]", "-map", "0:a:0?", // "?": a clip can have no sound
                    "-c:v", "libx264", "-preset", "veryfast", "-crf", "21",
                    "-c:a", "aac", "-b:a", "160k",
                    "-movflags", "+faststart",
                    output.toString()));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } finally {
            delete(folder);
        }
    }

    /** iw/ih = size of the picture, ow/oh = size of the part that is kept. */
    private static String picture(VerticalLayout layout) {
        if (layout.mode() == VerticalLayout.Mode.CROP) {
            return "[0:v:0]" + window(9, 16, layout.cropX()) + ",scale=1080:1920";
        }
        String camera = String.format(Locale.ROOT,
                "crop=w='min(iw*%.4f,ih*27/16)':h='ow*16/27':x='min(iw*%.4f,iw-ow)':y='min(ih*%.4f,ih-oh)'",
                layout.camWidth(), layout.camX(), layout.camY());
        return "[0:v:0]split[a][b];"
                + "[a]" + camera + ",scale=1080:640,setsar=1[cam];"
                + "[b]" + window(27, 32, layout.cropX()) + ",scale=1080:1280,setsar=1[game];"
                + "[cam][game]vstack";
    }

    /** The biggest part of the picture with that shape. */
    private static String window(int width, int height, double x) {
        return String.format(Locale.ROOT,
                "crop=w='min(iw,ih*%1$d/%2$d)':h='min(ih,iw*%2$d/%1$d)':x='(iw-ow)*%3$.4f':y='(ih-oh)/2'", width, height, x);
    }

    private static void delete(Path folder) {
        if (folder == null) {
            return;
        }
        try {
            Files.deleteIfExists(folder.resolve("texts.ass"));
            Files.deleteIfExists(folder);
        } catch (IOException e) {
            // a temporary folder: the system cleans it
        }
    }
}
