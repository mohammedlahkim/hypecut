package com.hypecut.moment;

import com.hypecut.SignedInTestAccount;
import com.hypecut.TestcontainersConfiguration;
import com.hypecut.account.AccountService;
import com.hypecut.clip.FfmpegClipper;
import com.hypecut.clip.VideoLibrary;
import com.hypecut.hype.HighlightService;
import com.hypecut.stream.CreateStreamRequest;
import com.hypecut.stream.MomentAction;
import com.hypecut.stream.Platform;
import com.hypecut.stream.SourceType;
import com.hypecut.stream.StreamService;
import com.hypecut.twitch.TwitchAccountService;
import com.hypecut.twitch.TwitchClipService;
import com.hypecut.vertical.VerticalService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import com.hypecut.hype.HypeResult;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** "Clip now" and the choice of what happens when the chat explodes, through the API. */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, SignedInTestAccount.class})
class ClipNowIntegrationTests {

    @Autowired
    private MockMvcTester mvc;
    @Autowired
    private AccountService accounts;
    @Autowired
    private StreamService streams;
    @Autowired
    private HighlightService highlights;

    @MockitoBean
    private VideoLibrary videos;
    @MockitoBean
    private TwitchAccountService twitch;
    @MockitoBean
    private TwitchClipService twitchClips;
    @MockitoBean
    private FfmpegClipper ffmpeg;
    @MockitoBean
    private VerticalService vertical;

    @Test
    void marksTheMomentAndTakesTheThirtySecondsBeforeTheClick() {
        UUID stream = stream(Platform.KICK);
        MvcTestResult made = clipNow(stream, true);
        assertThat(made).hasStatus(201).bodyJson().extractingPath("$.manual").isEqualTo(true);
        assertThat(highlights.listForStream(stream)).singleElement().satisfies(h -> {
            assertThat(h.hypeScore()).isZero();
            assertThat(h.detectedAt()).isCloseTo(Instant.now(), within(10, java.time.temporal.ChronoUnit.SECONDS));
        });

        // cut from a linked recording: 100 s after its start → from 70 s to 100 s
        var highlight = highlights.listForStream(stream).getFirst();
        streams.attachRecording(stream, "rec.mkv", highlight.detectedAt().minusSeconds(100));
        assertThat(mvc.post().uri("/api/highlights/{id}/clip", highlight.id())).hasStatus(202).bodyJson()
                .hasPathSatisfying("$.startSeconds", v -> v.assertThat().asNumber().satisfies(n -> assertThat(n.doubleValue()).isCloseTo(70, within(0.01))))
                .hasPathSatisfying("$.durationSeconds", v -> v.assertThat().asNumber().satisfies(n -> assertThat(n.doubleValue()).isCloseTo(30, within(0.01))));
    }

    @Test
    void refusesWhenNothingIsRecording() {
        UUID stream = stream(Platform.TWITCH);
        assertThat(clipNow(stream, false)).hasStatus(409).bodyJson().extractingPath("$.detail").asString().contains("Record this stream");

        streams.setObsAutoClip(stream, true);
        assertThat(clipNow(stream, false)).hasStatus(409).bodyJson().extractingPath("$.detail").asString().contains("OBS is not recording");
        assertThat(highlights.listForStream(stream)).isEmpty();

        when(videos.recordingInProgress(any())).thenReturn(Optional.of(new VideoLibrary.VideoFile("a.mkv", 1, Instant.now())));
        assertThat(clipNow(stream, false)).hasStatus(201);
    }

    @Test
    void asksTwitchEvenWhenItsAutomaticClipsAreOff() {
        UUID stream = stream(Platform.TWITCH);
        when(twitch.canClip(any())).thenReturn(true);
        streams.setMomentAction(stream, MomentAction.NONE);
        String channel = streams.get(stream).externalId();

        assertThat(clipNow(stream, false)).hasStatus(201);
        verify(twitchClips, timeout(3000)).clip(any(), eq(channel));
    }

    @Test
    void automaticTwitchClipsFollowTheChoice() {
        when(twitch.autoClipEnabled(any())).thenReturn(true);
        UUID stream = stream(Platform.TWITCH);
        streams.setMomentAction(stream, MomentAction.BIG);
        highlights.record(new HypeResult(stream, "x", Instant.now(), 74, 50, 10, 30, 8, false, true));
        verify(twitchClips, after(500).never()).clip(any(), anyString());
        highlights.record(new HypeResult(stream, "x", Instant.now(), 75, 50, 10, 30, 8, false, true));
        verify(twitchClips, timeout(3000)).clip(any(), anyString());
    }

    @Test
    void theChoiceIsKeptOnTheStream() {
        UUID stream = stream(Platform.KICK);
        assertThat(mvc.get().uri("/api/streams/{id}", stream)).bodyJson().extractingPath("$.momentAction").isEqualTo("VIDEO");
        assertThat(choose(stream, "{\"action\":\"SAVE\"}")).hasStatusOk();
        assertThat(mvc.get().uri("/api/streams/{id}", stream)).bodyJson().extractingPath("$.momentAction").isEqualTo("SAVE");
        assertThat(choose(stream, "{\"action\":\"PARTY\"}")).hasStatus(400);
        assertThat(choose(stream, "{}")).hasStatus(400);
    }

    @Test
    void theStreamOfAnotherAccountIsInvisible() {
        UUID other = accounts.signup("m-" + UUID.randomUUID() + "@example.com", "long-enough-password").id();
        UUID stream = streams.create(other, new CreateStreamRequest(Platform.KICK, SourceType.LIVE, "o" + System.nanoTime(), null)).id();
        assertThat(clipNow(stream, true)).hasStatus(404);
        assertThat(choose(stream, "{\"action\":\"SAVE\"}")).hasStatus(404);
    }

    private MvcTestResult clipNow(UUID stream, boolean recorder) {
        return mvc.post().uri("/api/streams/{id}/clip-now?recorder={r}", stream, recorder).exchange();
    }

    private MvcTestResult choose(UUID stream, String json) {
        return mvc.put().uri("/api/streams/{id}/moment-action", stream).contentType(MediaType.APPLICATION_JSON).content(json).exchange();
    }

    private UUID stream(Platform platform) {
        return streams.create(SignedInTestAccount.findOrCreate(accounts).id(),
                new CreateStreamRequest(platform, SourceType.LIVE, "m" + System.nanoTime(), null)).id();
    }
}
