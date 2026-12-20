package com.hypecut.clip;

import com.hypecut.SignedInTestAccount;
import com.hypecut.account.AccountService;
import com.hypecut.stream.CreateStreamRequest;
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

import com.hypecut.hype.HighlightService;
import com.hypecut.hype.HypeResult;
import com.hypecut.stream.Platform;
import com.hypecut.stream.SourceType;
import com.hypecut.stream.StreamService;
import com.hypecut.vertical.VerticalService;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.UUID;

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
@Import({TestcontainersConfiguration.class, SignedInTestAccount.class})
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

    /** Not the subject here (see VerticalApiIntegrationTests). */
    @MockitoBean
    private VerticalService vertical;

    @BeforeEach
    void setUp() throws Exception {
        Files.createDirectories(root.resolve("videos"));
        Files.writeString(root.resolve("videos/my-stream.mp4"), "fake source video");
        doAnswer(call -> Files.writeString(call.getArgument(3, Path.class), "fake clip bytes"))
                .when(ffmpeg).cut(any(), anyDouble(), anyDouble(), any());
        doAnswer(call -> Files.copy(call.getArgument(0, Path.class), call.getArgument(3, Path.class)))
                .when(ffmpeg).cutUpload(any(), anyDouble(), anyDouble(), any());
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

    // ---------- highlight → clip, from the user's recording ----------

    @Autowired
    private StreamService streams;

    @Autowired
    private HighlightService highlights;

    @Test
    void cutsAHighlightOutOfTheLinkedRecording() throws Exception {
        Instant recordingStart = Instant.parse("2026-12-16T18:00:00Z");
        UUID streamId = ownedStream("rec_");
        UUID highlightId = highlight(streamId, recordingStart.plusSeconds(100)); // 1:40 into the recording

        // no recording linked yet → clear 400
        assertThat(mvc.post().uri("/api/highlights/{id}/clip", highlightId)).hasStatus(400);

        assertThat(mvc.put().uri("/api/streams/{id}/recording", streamId).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"video":"my-stream.mp4","startedAt":"2026-12-16T18:00:00Z"}
                        """))
                .hasStatusOk()
                .bodyJson().extractingPath("$.recordingVideo").isEqualTo("my-stream.mp4");

        MvcTestResult created = mvc.post().uri("/api/highlights/{id}/clip", highlightId).exchange();
        assertThat(created).hasStatus(202);
        // 25 s before the detection → 5 s after: from 75 s, 30 s long
        assertThat(created).bodyJson().extractingPath("$.startSeconds").isEqualTo(75.0);
        assertThat(created).bodyJson().extractingPath("$.durationSeconds").isEqualTo(30.0);
        assertThat(created).bodyJson().extractingPath("$.highlightId").isEqualTo(highlightId.toString());
        String location = created.getResponse().getHeader("Location");
        assertThat(waitForEndStatus(location)).isEqualTo("READY");

        // asking again returns the same clip instead of cutting it twice
        assertThat(mvc.post().uri("/api/highlights/{id}/clip", highlightId))
                .bodyJson().extractingPath("$.id").isEqualTo(location.substring(11));
        assertThat(mvc.get().uri("/api/clips?streamId={id}", streamId))
                .bodyJson().extractingPath("$.length()").isEqualTo(1);

        // a highlight from before the recording started cannot be cut
        UUID tooEarly = highlight(streamId, recordingStart.minusSeconds(60));
        assertThat(mvc.post().uri("/api/highlights/{id}/clip", tooEarly)).hasStatus(400);

        // deleting the clip removes it and its file
        assertThat(mvc.delete().uri(location)).hasStatus(204);
        assertThat(mvc.get().uri(location)).hasStatus(404);
    }

    @Test
    void deletingAStreamKeepsItsClipsButUnlinksThem() throws Exception {
        UUID streamId = ownedStream("del_");
        streams.attachRecording(streamId, "my-stream.mp4", Instant.parse("2026-12-16T18:00:00Z"));
        UUID highlightId = highlight(streamId, Instant.parse("2026-12-16T18:01:00Z"));
        String location = mvc.post().uri("/api/highlights/{id}/clip", highlightId).exchange().getResponse().getHeader("Location");
        assertThat(waitForEndStatus(location)).isEqualTo("READY");

        assertThat(mvc.delete().uri("/api/streams/{id}", streamId)).hasStatus(204);

        assertThat(mvc.get().uri("/api/streams/{id}", streamId)).hasStatus(404);
        assertThat(mvc.get().uri(location)).hasStatusOk().bodyJson().extractingPath("$.highlightId").isNull();
    }

    // ---------- highlight → clip, recorded by the browser (clip recorder) ----------

    @Test
    void cutsAHighlightOutOfTheRecordingSentByTheBrowser() throws Exception {
        UUID highlightId = highlight(ownedStream("tab_"), Instant.now());

        MvcTestResult created = upload(highlightId, "video/webm", "webm bytes", "12.5", "30");
        assertThat(created).hasStatus(202);
        assertThat(created).bodyJson().extractingPath("$.highlightId").isEqualTo(highlightId.toString());
        assertThat(created).bodyJson().extractingPath("$.startSeconds").isEqualTo(12.5);
        assertThat(created).bodyJson().extractingPath("$.sourceVideo").asString().startsWith("tab_");
        String location = created.getResponse().getHeader("Location");
        assertThat(waitForEndStatus(location)).isEqualTo("READY");
        assertThat(mvc.get().uri(location + "/file")).hasStatusOk().hasBodyTextEqualTo("webm bytes");

        // the upload was only needed for the cut: nothing is left of it
        try (var left = Files.list(root.resolve("clips/uploads"))) {
            assertThat(left).isEmpty();
        }
        // sending the same moment twice gives the same clip
        assertThat(upload(highlightId, "video/webm", "webm bytes", "0", "30"))
                .bodyJson().extractingPath("$.id").isEqualTo(location.substring(11));
    }

    @Test
    void refusesBadRecordingsFromTheBrowser() {
        UUID highlightId = highlight(ownedStream("bad_"), Instant.now());
        assertThat(upload(highlightId, "video/webm", "", "0", "30")).hasStatus(400);
        assertThat(upload(highlightId, "video/webm", "x", "-1", "30")).hasStatus(400);
        assertThat(upload(highlightId, "video/webm", "x", "0", "0")).hasStatus(400);
        assertThat(upload(highlightId, "video/webm", "x", "0", "NaN")).hasStatus(400);
        assertThat(upload(highlightId, "video/webm", "x", "0", "600")).hasStatus(400);
        assertThat(upload(highlightId, "text/plain", "x", "0", "30")).hasStatus(415);
        assertThat(upload(UUID.randomUUID(), "video/webm", "x", "0", "30")).hasStatus(404);
    }

    @Test
    void refusesARecordingForAStreamOfAnotherAccount() {
        UUID other = accounts.signup("other-" + UUID.randomUUID() + "@example.com", "long-enough-password").id();
        UUID stream = streams.create(other, new CreateStreamRequest(Platform.KICK, SourceType.LIVE, "o" + System.nanoTime(), null)).id();
        assertThat(upload(highlight(stream, Instant.now()), "video/webm", "x", "0", "30")).hasStatus(404);
    }

    private MvcTestResult upload(UUID highlightId, String type, String bytes, String start, String duration) {
        return mvc.post().uri("/api/highlights/{id}/recording?startSeconds={s}&durationSeconds={d}", highlightId, start, duration)
                .contentType(type).content(bytes.getBytes()).exchange();
    }

    @Autowired
    private AccountService accounts;

    /** A stream of the signed-in test account (the API only shows an account its own streams). */
    private UUID ownedStream(String prefix) {
        UUID owner = SignedInTestAccount.findOrCreate(accounts).id();
        String channel = prefix + UUID.randomUUID().toString().substring(0, 8);
        return streams.create(owner, new CreateStreamRequest(Platform.KICK, SourceType.LIVE, channel, null)).id();
    }

    private UUID highlight(UUID streamId, Instant at) {
        return highlights.record(new HypeResult(streamId, "test", at, 80, 50, 10, 30, 8, false, true)).id();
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
