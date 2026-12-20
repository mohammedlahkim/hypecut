package com.hypecut.vertical;

import com.hypecut.clip.ClipProperties;
import com.hypecut.clip.Ffmpeg;
import com.hypecut.vertical.VerticalLayout.Mode;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIf;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import javax.imageio.ImageIO;
import java.awt.Color;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/** With the real FFmpeg, like FfmpegClipperTests. Colours tell which part of the picture ended up where. */
@EnabledIf("ffmpegInstalled")
class VerticalRendererTests {

    private static final String FFMPEG = System.getenv().getOrDefault("FFMPEG_PATH", "ffmpeg");
    private static final String NOTHING = AssWriter.write(List.of(), "", Mode.CROP, 2);

    @TempDir
    static Path dir;

    static boolean ffmpegInstalled() {
        try {
            return new ProcessBuilder(FFMPEG, "-version").redirectErrorStream(true)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD).start().waitFor() == 0;
        } catch (Exception e) {
            return false;
        }
    }

    /** Red on the left half, blue on the right half, a green camera in the bottom left corner. */
    @BeforeAll
    static void source() {
        picture(dir.resolve("wide.mp4"), 1280, 720, true);
    }

    private static void picture(Path file, int width, int height, boolean sound) {
        List<String> args = new ArrayList<>(List.of("-f", "lavfi", "-i", "color=red:size=%dx%d:rate=25:duration=2".formatted(width, height)));
        if (sound) {
            args.addAll(List.of("-f", "lavfi", "-i", "sine=duration=2", "-c:a", "aac"));
        }
        args.addAll(List.of("-vf", "drawbox=x=iw/2:w=iw/2:h=ih:color=blue:t=fill,drawbox=x=0:y=ih*0.7:w=iw*0.3:h=ih*0.3:color=lime:t=fill",
                "-pix_fmt", "yuv420p", "-c:v", "libx264", file.toString()));
        Ffmpeg.run(FFMPEG, null, args);
    }

    private static BufferedImage frame(Path video) throws Exception {
        Path png = Files.createTempFile(dir, "frame", ".png");
        Ffmpeg.run(FFMPEG, null, List.of("-ss", "1", "-i", video.toString(), "-frames:v", "1", png.toString()));
        return ImageIO.read(png.toFile());
    }

    private static String colour(BufferedImage image, int x, int y) {
        Color c = new Color(image.getRGB(x, y));
        return c.getRed() > 200 && c.getGreen() > 200 && c.getBlue() > 200 ? "white"
                : c.getRed() > 150 ? "red" : c.getBlue() > 150 ? "blue" : c.getGreen() > 150 ? "green" : "dark";
    }

    private static BufferedImage render(Path input, VerticalLayout layout, String ass) throws Exception {
        Path out = Files.createTempFile(dir, "out", ".mp4");
        new VerticalRenderer(new ClipProperties(FFMPEG, "", "", 120)).render(input, layout, ass, out);
        BufferedImage image = frame(out);
        assertThat(image.getWidth()).isEqualTo(1080);
        assertThat(image.getHeight()).isEqualTo(1920);
        return image;
    }

    @Test
    void keepsTheChosenPartOfThePicture() throws Exception {
        Path wide = dir.resolve("wide.mp4");
        assertThat(colour(render(wide, new VerticalLayout(Mode.CROP, 0, 0, 0, 0.25), NOTHING), 540, 300)).isEqualTo("red");
        assertThat(colour(render(wide, new VerticalLayout(Mode.CROP, 1, 0, 0, 0.25), NOTHING), 540, 300)).isEqualTo("blue");
    }

    @Test
    void putsTheCameraAboveTheGame() throws Exception {
        BufferedImage image = render(dir.resolve("wide.mp4"), new VerticalLayout(Mode.FACECAM, 1, 0.01, 0.72, 0.25), NOTHING);
        assertThat(List.of(colour(image, 20, 20), colour(image, 1060, 600), colour(image, 540, 700), colour(image, 540, 1900)))
                .containsExactly("green", "green", "blue", "blue");
    }

    /** Camera sticking out of the picture, tiny or tall sources, no sound: always a full vertical video. */
    @ParameterizedTest
    @CsvSource({"746,420", "300,900", "202,202"})
    void worksWithAnySize(int width, int height) throws Exception {
        Path odd = dir.resolve("odd-" + width + ".mp4");
        picture(odd, width, height, false);
        render(odd, new VerticalLayout(Mode.FACECAM, 0.5, 1, 1, 1), NOTHING);
        render(odd, new VerticalLayout(Mode.CROP, 1, 0, 0, 0.25), NOTHING);
    }

    @Test
    void drawsTheHookAndTheCaptions() throws Exception {
        String ass = AssWriter.write(List.of(new CaptionLine(0, 2, "MMMMMMMM")), "MMMM", Mode.CROP, 2);
        BufferedImage image = render(dir.resolve("wide.mp4"), new VerticalLayout(Mode.CROP, 0, 0, 0, 0.25), ass);
        assertThat(whitePixels(image, 180, 420)).isGreaterThan(5000);
        assertThat(whitePixels(image, 1300, 1500)).isGreaterThan(5000);
        assertThat(whitePixels(image, 500, 1200)).isZero();
    }

    private static int whitePixels(BufferedImage image, int from, int to) {
        int n = 0;
        for (int y = from; y < to; y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                if (colour(image, x, y).equals("white")) n++;
            }
        }
        return n;
    }

    @Test
    void saysWhyThereAreNoCaptions() throws Exception {
        Path silent = dir.resolve("silent.mp4");
        picture(silent, 320, 180, false);
        ClipProperties clips = new ClipProperties(FFMPEG, "", "", 120);
        Path model = Files.writeString(dir.resolve("model.bin"), "not a model");

        assertThat(new SpeechToText(clips, new CaptionProperties(model.toString())).transcribe(silent).note()).contains("no sound");
        assertThat(new SpeechToText(clips, new CaptionProperties(model.toString())).transcribe(dir.resolve("wide.mp4")).note())
                .contains("could not be read");
        assertThat(new SpeechToText(clips, new CaptionProperties(dir.resolve("none.bin").toString())).transcribe(silent).note())
                .contains("get-caption-model");
    }
}
