package com.hypecut.vertical;

import com.hypecut.SignedInTestAccount;
import com.hypecut.TestcontainersConfiguration;
import com.hypecut.account.AccountService;
import com.hypecut.clip.Clip;
import com.hypecut.clip.ClipRepository;
import com.hypecut.clip.ClipStatus;
import com.hypecut.clip.FfmpegClipper;
import com.hypecut.hype.HighlightService;
import com.hypecut.hype.HypeResult;
import com.hypecut.stream.CreateStreamRequest;
import com.hypecut.stream.MomentAction;
import com.hypecut.stream.Platform;
import com.hypecut.stream.SourceType;
import com.hypecut.stream.StreamService;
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
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;

/** The vertical version through the API. FFmpeg and the speech model are fakes (real ones: VerticalRendererTests). */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, SignedInTestAccount.class})
class VerticalApiIntegrationTests {

    private static final String CROP = "{\"mode\":\"CROP\",\"cropX\":0.5,\"camX\":0,\"camY\":0,\"camWidth\":0.25}";
    private static final String FACECAM = "{\"mode\":\"FACECAM\",\"cropX\":0.4,\"camX\":0.7,\"camY\":0.6,\"camWidth\":0.3}";

    @TempDir
    static Path root;

    @DynamicPropertySource
    static void folders(DynamicPropertyRegistry registry) {
        registry.add("hypecut.clips.videos-dir", () -> root.resolve("videos").toString());
        registry.add("hypecut.clips.output-dir", () -> root.resolve("clips").toString());
    }

    @Autowired
    private MockMvcTester mvc;
    @Autowired
    private AccountService accounts;
    @Autowired
    private StreamService streams;
    @Autowired
    private HighlightService highlights;
    @Autowired
    private ClipRepository clips;
    @Autowired
    private VerticalClipRepository verticals;
    @Autowired
    private VerticalService service;

    @MockitoBean
    private FfmpegClipper ffmpeg;
    @MockitoBean
    private SpeechToText speech;
    @MockitoBean
    private VerticalRenderer renderer;

    @BeforeEach
    void setUp() {
        doAnswer(call -> Files.copy(call.getArgument(0, Path.class), call.getArgument(3, Path.class)))
                .when(ffmpeg).cutUpload(any(), anyDouble(), anyDouble(), any());
        when(speech.transcribe(any())).thenReturn(new SpeechToText.Transcript(
                List.of(new CaptionLine(1, 2.5, "No way"), new CaptionLine(2.5, 4, "that worked!")), null));
        // the fake video contains the texts that were to be drawn
        doAnswer(call -> Files.writeString(call.getArgument(3, Path.class), call.getArgument(2, String.class)))
                .when(renderer).render(any(), any(), any(), any(), any());
    }

    @Test
    void everyClipGetsAVerticalVersionByItself() throws Exception {
        UUID clip = clip(stream());
        String made = waitUntilDone(clip);
        assertThat(made).contains("\"READY\"", "\"hook\":\"No way that worked!\"", "\"channel\":true",
                "{\"start\":1.0,\"end\":2.5,\"text\":\"No way\"}");
        assertThat(mvc.get().uri("/api/clips/{id}/vertical/file?download=true", clip)).hasStatusOk()
                .headers().hasHeaderSatisfying("Content-Disposition", v -> assertThat(v.toString()).contains("attachment", "hypeclutch-vertical-"));
    }

    @Test
    void aClipKeptForLaterWaitsForTheUser() throws Exception {
        UUID stream = stream();
        streams.setMomentAction(stream, MomentAction.SAVE);
        UUID clip = clip(stream);
        for (int i = 0; i < 100 && clips.findById(clip).orElseThrow().getStatus() != ClipStatus.READY; i++) Thread.sleep(50);
        Thread.sleep(200);
        assertThat(vertical(clip)).contains("\"status\":null");
        assertThat(mvc.get().uri("/api/verticals")).hasStatusOk().bodyText().doesNotContain(clip.toString());

        assertThat(save(clip, CROP, null, true, null, false)).hasStatus(202);
        assertThat(waitUntilDone(clip)).contains("\"READY\"");
        assertThat(mvc.get().uri("/api/verticals")).bodyText().contains(clip.toString());
    }

    @Test
    void theUserCorrectsTheTextsAndTheVideoIsMadeAgain() throws Exception {
        UUID clip = clip(stream());
        String before = waitUntilDone(clip);

        assertThat(save(clip, CROP, "\"My hook\"", true, "[{\"start\":1,\"end\":2,\"text\":\"Corrected\\twords\"}]", false)).hasStatus(202);
        String after = waitUntilDone(clip);
        assertThat(after).contains("My hook", "Corrected words").doesNotContain("No way");
        assertThat(url(after)).isNotEqualTo(url(before)); // otherwise the browser would show the old one
        assertThat(file(clip)).contains("My hook", "CORRECTED", "WORDS");
        assertThat(filesOf(clip)).isEqualTo(1); // the old video is gone

        // no captions, no hook; the lines are kept for the day captions are turned on again
        assertThat(save(clip, CROP, "\"\"", false, null, false)).hasStatus(202);
        assertThat(waitUntilDone(clip)).contains("Corrected words");
        assertThat(file(clip)).doesNotContain("Dialogue");
    }

    @Test
    void theUserChoosesTheLookOfTheCaptions() throws Exception {
        UUID stream = stream();
        UUID clip = clip(stream);
        assertThat(waitUntilDone(clip)).contains("\"style\":\"POP\"");
        assertThat(look(clip, "BOX", "[{\"start\":1,\"end\":2,\"text\":\"Mine\",\"words\":[1.0]}]", false)).hasStatus(202);
        assertThat(waitUntilDone(clip)).contains("\"style\":\"BOX\"", "\"color\":\"RED\"", "Mine");
        assertThat(file(clip)).contains(",Box,");
        assertThat(waitUntilDone(clip(stream))).contains("\"style\":\"BOX\""); // kept for the channel

        assertThat(look(clip, "CLASSIC", "null", true)).hasStatus(202); // listens again
        assertThat(waitUntilDone(clip)).contains("No way").doesNotContain("Mine");
        assertThat(look(clip, "HUGE", "null", false)).hasStatus(400);
    }

    @Test
    void theUserCutsTheStartAndTheEnd() throws Exception {
        UUID clip = clip(stream()); // 30 s, "No way" from 1 to 2.5 s, "that worked!" from 2.5 to 4 s
        assertThat(waitUntilDone(clip)).contains("\"trimStart\":0.0", "\"trimEnd\":null");

        assertThat(trim(clip, "2.5", "10")).hasStatus(202);
        assertThat(waitUntilDone(clip)).contains("\"trimStart\":2.5", "\"trimEnd\":10.0", "No way"); // the lines are all kept
        assertThat(file(clip)).contains("0:00:00.00,0:00:00.", "THAT", "WORKED!").doesNotContain("WAY");

        assertThat(trim(clip, "0", "null")).hasStatus(202); // the original is untouched: everything can come back
        waitUntilDone(clip);
        assertThat(file(clip)).contains("0:00:01.00,", "NO", "WAY");

        assertThat(trim(clip, "-1", "10")).hasStatus(400);
        assertThat(trim(clip, "5", "5.5")).hasStatus(400); // too short
        assertThat(trim(clip, "29.5", "null")).hasStatus(400);
        assertThat(trim(clip, "0", "31")).hasStatus(400); // after the end
    }

    @Test
    void theLayoutOfAChannelIsUsedForItsNextClips() throws Exception {
        UUID stream = stream();
        UUID first = clip(stream);
        assertThat(waitUntilDone(first)).contains("\"mode\":\"CROP\"");
        assertThat(save(first, FACECAM, "\"a\"", true, null, true)).hasStatus(202);
        waitUntilDone(first);

        assertThat(waitUntilDone(clip(stream))).contains("\"mode\":\"FACECAM\"", "\"camX\":0.7");
        assertThat(waitUntilDone(clip(stream()))).contains("\"mode\":\"CROP\""); // another channel
    }

    @Test
    void aClipWithoutCaptionsSaysWhyAndTriesAgain() throws Exception {
        when(speech.transcribe(any())).thenReturn(new SpeechToText.Transcript(List.of(), "No captions: because"));
        UUID clip = clip(stream());
        assertThat(waitUntilDone(clip)).contains("\"READY\"", "No captions: because", "\"lines\":null", "Chat went wild");

        when(speech.transcribe(any())).thenReturn(new SpeechToText.Transcript(List.of(new CaptionLine(0, 1, "Now it works")), null));
        assertThat(save(clip, CROP, null, true, null, false)).hasStatus(202);
        assertThat(waitUntilDone(clip)).contains("Now it works", "\"note\":null");
    }

    @Test
    void nothingChangesWhileTheVideoIsBeingMade() throws Exception {
        CountDownLatch finish = new CountDownLatch(1);
        doAnswer(call -> {
            finish.await();
            return Files.writeString(call.getArgument(3, Path.class), "video");
        }).when(renderer).render(any(), any(), any(), any(), any());
        UUID clip = clip(stream());
        try {
            for (int i = 0; i < 100 && !vertical(clip).contains("PROCESSING"); i++) Thread.sleep(50);
            assertThat(save(clip, CROP, "\"x\"", true, null, false)).hasStatus(409);
            assertThat(mvc.delete().uri("/api/clips/{id}", clip)).hasStatus(409);
            assertThat(mvc.get().uri("/api/clips/{id}/vertical/file", clip)).hasStatus(409);
        } finally {
            finish.countDown();
        }
        assertThat(waitUntilDone(clip)).contains("\"READY\"");
        assertThat(mvc.delete().uri("/api/clips/{id}", clip)).hasStatus(204);
        assertThat(filesOf(clip)).isZero();
        assertThat(verticals.findById(clip)).isEmpty();
    }

    @Test
    void aFailureIsReportedAndCanBeRetried() throws Exception {
        doAnswer(call -> {
            throw new FfmpegClipper.ClipFailedException("broken picture");
        }).when(renderer).render(any(), any(), any(), any(), any());
        UUID clip = clip(stream());
        assertThat(waitUntilDone(clip)).contains("\"FAILED\"", "broken picture");
        setUp();
        assertThat(save(clip, CROP, null, true, null, false)).hasStatus(202);
        assertThat(waitUntilDone(clip)).contains("\"READY\"", "\"error\":null");
    }

    @Test
    void aVideoInterruptedByARestartCanBeMadeAgain() {
        UUID clip = oldClip(SignedInTestAccount.findOrCreate(accounts).id());
        verticals.save(new VerticalClip(clip, VerticalLayout.DEFAULT, CaptionLook.DEFAULT));
        service.onStart();
        assertThat(mvc.get().uri("/api/clips/{id}/vertical", clip)).hasStatusOk().bodyJson().extractingPath("$.status").isEqualTo("FAILED");
    }

    @Test
    void refusesBadChoices() throws Exception {
        UUID clip = clip(stream());
        waitUntilDone(clip);
        assertThat(save(clip, CROP.replace("0.5", "1.5"), null, true, null, false)).hasStatus(400);
        assertThat(save(clip, CROP.replace("CROP", "ROUND"), null, true, null, false)).hasStatus(400);
        assertThat(save(clip, "null", null, true, null, false)).hasStatus(400);
        assertThat(save(clip, CROP, "\"" + "x".repeat(101) + "\"", true, null, false)).hasStatus(400);
        assertThat(save(clip, CROP, null, true, "[{\"start\":2,\"end\":1,\"text\":\"x\"}]", false)).hasStatus(400);
        assertThat(save(clip, CROP, null, true, "[null]", false)).hasStatus(400);
    }

    @Test
    void aClipOlderThanThisFeatureHasNoVerticalVersionYet() {
        UUID clip = oldClip(SignedInTestAccount.findOrCreate(accounts).id());
        assertThat(mvc.get().uri("/api/clips/{id}/vertical", clip)).hasStatusOk().bodyJson().extractingPath("$.status").isNull();
        assertThat(mvc.get().uri("/api/clips/{id}/vertical/file", clip)).hasStatus(404);
    }

    @Test
    void theClipsOfAnotherAccountAreInvisible() {
        UUID clip = oldClip(accounts.signup("v-" + UUID.randomUUID() + "@example.com", "long-enough-password").id());
        assertThat(mvc.get().uri("/api/clips/{id}/vertical", clip)).hasStatus(404);
        assertThat(mvc.get().uri("/api/clips/{id}/vertical/file", clip)).hasStatus(404);
        assertThat(save(clip, CROP, null, true, null, false)).hasStatus(404);
    }

    // ---------- helpers ----------

    private UUID stream() {
        return streams.create(SignedInTestAccount.findOrCreate(accounts).id(),
                new CreateStreamRequest(Platform.KICK, SourceType.LIVE, "v" + System.nanoTime(), null)).id();
    }

    private UUID clip(UUID stream) throws Exception {
        UUID highlight = highlights.record(new HypeResult(stream, "test", Instant.now(), 80, 50, 10, 30, 8, false, true)).id();
        MvcTestResult made = mvc.post().uri("/api/highlights/{id}/recording?startSeconds=0&durationSeconds=30", highlight)
                .contentType("video/webm").content("webm".getBytes()).exchange();
        assertThat(made).hasStatus(202);
        return UUID.fromString(made.getResponse().getHeader("Location").substring("/api/clips/".length()));
    }

    /** A clip that never announced itself as ready. */
    private UUID oldClip(UUID owner) {
        return clips.saveAndFlush(new Clip(owner, "old.mp4", 0, 30)).getId();
    }

    private MvcTestResult save(UUID clip, String layout, String hook, boolean captions, String lines, boolean forChannel) {
        return mvc.put().uri("/api/clips/{id}/vertical", clip).contentType(MediaType.APPLICATION_JSON)
                .content("{\"layout\":%s,\"hook\":%s,\"captionsOn\":%s,\"lines\":%s,\"forChannel\":%s}"
                        .formatted(layout, hook, captions, lines, forChannel)).exchange();
    }

    private MvcTestResult look(UUID clip, String style, String lines, boolean listenAgain) {
        return mvc.put().uri("/api/clips/{id}/vertical", clip).contentType(MediaType.APPLICATION_JSON)
                .content("{\"layout\":%s,\"hook\":\"\",\"captionsOn\":true,\"forChannel\":true,\"lines\":%s,\"listenAgain\":%s,\"look\":{\"style\":\"%s\",\"color\":\"RED\",\"position\":\"TOP\"}}"
                        .formatted(CROP, lines, listenAgain, style)).exchange();
    }

    private MvcTestResult trim(UUID clip, String start, String end) {
        return mvc.put().uri("/api/clips/{id}/vertical", clip).contentType(MediaType.APPLICATION_JSON)
                .content("{\"layout\":%s,\"hook\":\"\",\"captionsOn\":true,\"forChannel\":false,\"trimStart\":%s,\"trimEnd\":%s}"
                        .formatted(CROP, start, end)).exchange();
    }

    private String vertical(UUID clip) throws Exception {
        return mvc.get().uri("/api/clips/{id}/vertical", clip).exchange().getResponse().getContentAsString();
    }

    private String waitUntilDone(UUID clip) throws Exception {
        for (int i = 0; i < 100; i++) {
            String body = vertical(clip);
            if (body.contains("\"READY\"") || body.contains("\"FAILED\"")) return body;
            Thread.sleep(50);
        }
        return "TIMEOUT";
    }

    private String file(UUID clip) throws Exception {
        return mvc.get().uri("/api/clips/{id}/vertical/file", clip).exchange().getResponse().getContentAsString();
    }

    private static String url(String body) {
        return body.replaceAll(".*\"fileUrl\":\"([^\"]+)\".*", "$1");
    }

    private static long filesOf(UUID clip) throws Exception {
        try (var files = Files.list(root.resolve("clips"))) {
            return files.filter(f -> f.getFileName().toString().startsWith("vertical-" + clip)).count();
        }
    }
}
