package com.hypecut.clip;

import com.hypecut.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.doAnswer;

/**
 * Whole flow through the API: request a clip → 202 → the background worker runs → READY → download.
 * FFmpeg itself is replaced by a fake that writes a small file (the real one is tested in FfmpegClipperTests).
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class ClipApiIntegrationTests {

    @TempDir
    static Path root;

    @DynamicPropertySource
    static void folders(DynamicPropertyRegistry registry) {
        registry.add("hypecut.clips.videos-dir", () -> root.resolve("videos").toString());
        registry.add("hypecut.clips.output-dir", () -> root.resolve("clips").toString());
    }

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private FfmpegClipper ffmpeg;

    @BeforeEach
    void setUp() throws Exception {
        Files.createDirectories(root.resolve("videos"));
        Files.writeString(root.resolve("videos/my-stream.mp4"), "fake source video");
        doAnswer(call -> Files.writeString(call.getArgument(3, Path.class), "fake clip bytes"))
                .when(ffmpeg).cut(any(), anyDouble(), anyDouble(), any());
    }

    @Test
    void listsTheVideosOfTheFolder() {
        assertThat(mvc.get().uri("/api/videos"))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$[0].name").isEqualTo("my-stream.mp4");
    }

    @Test
    void aRequestedClipBecomesReadyAndCanBeDownloaded() throws Exception {
        MvcTestResult created = post("""
                {"video":"my-stream.mp4","startSeconds":12.5,"durationSeconds":30}
                """);
        assertThat(created).hasStatus(202);
        String location = created.getResponse().getHeader("Location");

        String status = waitForEndStatus(location);
        assertThat(status).isEqualTo("READY");

        assertThat(mvc.get().uri(location + "/file?download=true"))
                .hasStatusOk()
                .hasContentType("video/mp4")
                .hasHeader("Content-Disposition", "attachment; filename=\"hypecut-" + location.substring(11) + ".mp4\"")
                .hasBodyTextEqualTo("fake clip bytes");
    }

    @Test
    void anFfmpegErrorEndsAsFailedWithTheReason() throws Exception {
        doAnswer(call -> {
            throw new FfmpegClipper.ClipFailedException("FFmpeg failed (exit 1): invalid data");
        }).when(ffmpeg).cut(any(), anyDouble(), anyDouble(), any());

        String location = post("""
                {"video":"my-stream.mp4","startSeconds":0,"durationSeconds":10}
                """).getResponse().getHeader("Location");

        assertThat(waitForEndStatus(location)).isEqualTo("FAILED");
        assertThat(mvc.get().uri(location)).bodyJson().extractingPath("$.error").asString().contains("invalid data");
        assertThat(mvc.get().uri(location + "/file")).hasStatus(409); // no file for a failed clip
    }

    @Test
    void refusesBadRequestsBeforeCreatingAnything() {
        assertThat(post("""
                {"video":"../secret.mp4","startSeconds":0,"durationSeconds":10}
                """)).hasStatus(400);
        assertThat(post("""
                {"video":"missing.mp4","startSeconds":0,"durationSeconds":10}
                """)).hasStatus(400);
        assertThat(post("""
                {"video":"my-stream.mp4","startSeconds":0,"durationSeconds":600}
                """)).hasStatus(400); // longer than the 120 s maximum
        assertThat(post("""
                {"video":"my-stream.mp4","startSeconds":-5,"durationSeconds":10}
                """)).hasStatus(400);
    }

    private MvcTestResult post(String json) {
        return mvc.post().uri("/api/clips").contentType(MediaType.APPLICATION_JSON).content(json).exchange();
    }

    /** The worker runs in the background: ask again until the clip is READY or FAILED (max 10 s). */
    private String waitForEndStatus(String location) throws Exception {
        for (int i = 0; i < 100; i++) {
            String body = mvc.get().uri(location).exchange().getResponse().getContentAsString();
            if (body.contains("\"READY\"")) return "READY";
            if (body.contains("\"FAILED\"")) return "FAILED";
            Thread.sleep(100);
        }
        return "TIMEOUT";
    }
}
