package com.hypecut.clip;

import com.hypecut.hype.HighlightDetectedEvent;
import com.hypecut.hype.HighlightResponse;
import com.hypecut.hype.HighlightService;
import com.hypecut.stream.MomentAction;
import com.hypecut.stream.Platform;
import com.hypecut.stream.SourceType;
import com.hypecut.stream.StreamResponse;
import com.hypecut.stream.StreamService;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Auto-clip from OBS: each highlight of a stream with the option on is cut from the recording OBS is writing. */
class ObsAutoClipperTests {

    private static final Instant MOMENT = Instant.parse("2026-12-18T20:00:00Z");
    private static final Instant OBS_START = MOMENT.minus(Duration.ofMinutes(20));
    private static final String OBS_FILE = "2026-12-18 20-40-00.mkv";

    private final StreamService streams = mock(StreamService.class);
    private final HighlightService highlights = mock(HighlightService.class);
    private final VideoLibrary videos = mock(VideoLibrary.class);
    private final ClipService clips = mock(ClipService.class);
    private final ObsAutoClipper clipper = new ObsAutoClipper(streams, highlights, videos, clips);

    private final UUID streamId = UUID.randomUUID();
    private final UUID highlightId = UUID.randomUUID();
    private final HighlightDetectedEvent event = new HighlightDetectedEvent(highlightId, streamId);

    private StreamResponse stream(boolean autoClip, String recording, Instant recordingStart) {
        return new StreamResponse(streamId, Platform.KICK, SourceType.LIVE, "me", null, MOMENT, MOMENT, recording, recordingStart, autoClip, action);
    }

    private MomentAction action = MomentAction.VIDEO;
    private boolean manual;

    @Test
    void followsTheChoiceOfTheUser() {
        highlightAtMoment(); // score 80
        when(videos.recordingInProgress(MOMENT)).thenReturn(Optional.of(new VideoLibrary.VideoFile(OBS_FILE, 1000, OBS_START)));

        action = MomentAction.NONE;
        when(streams.get(streamId)).thenReturn(stream(true, OBS_FILE, OBS_START));
        clipper.clipNow(event);
        verify(clips, never()).createForHighlight(any());

        manual = true; // "Clip now" is always clipped
        highlightAtMoment();
        clipper.clipNow(event);
        verify(clips).createForHighlight(highlightId);
    }

    @Test
    void onlyBigMomentsReachTheBigChoice() {
        assertThat(MomentAction.BIG.clips(74)).isFalse();
        assertThat(MomentAction.BIG.clips(75)).isTrue();
        assertThat(MomentAction.VIDEO.clips(50)).isTrue();
        assertThat(MomentAction.SAVE.clips(50)).isTrue();
        assertThat(MomentAction.NONE.clips(100)).isFalse();
    }

    private void highlightAtMoment() {
        when(highlights.get(highlightId)).thenReturn(new HighlightResponse(highlightId, streamId, MOMENT, 80, 40, 10, 20, 8, null, null, manual, 0, 0, null));
    }

    @Test
    void linksTheRecordingInProgressThenCutsTheHighlight() {
        when(streams.get(streamId)).thenReturn(stream(true, null, null));
        highlightAtMoment();
        when(videos.recordingInProgress(MOMENT)).thenReturn(Optional.of(new VideoLibrary.VideoFile(OBS_FILE, 1000, OBS_START)));

        clipper.clipNow(event);

        var order = inOrder(streams, clips);
        order.verify(streams).attachRecording(streamId, OBS_FILE, OBS_START);
        order.verify(clips).createForHighlight(highlightId);
    }

    @Test
    void keepsTheRecordingAlreadyLinked() {
        when(streams.get(streamId)).thenReturn(stream(true, OBS_FILE, OBS_START));
        highlightAtMoment();
        when(videos.recordingInProgress(MOMENT)).thenReturn(Optional.of(new VideoLibrary.VideoFile(OBS_FILE, 1000, OBS_START)));

        clipper.clipNow(event);

        verify(streams, never()).attachRecording(any(), any(), any());
        verify(clips).createForHighlight(highlightId);
    }

    @Test
    void doesNothingWhenTheStreamHasAutoClipOff() {
        when(streams.get(streamId)).thenReturn(stream(false, null, null));

        clipper.clipNow(event);

        verify(clips, never()).createForHighlight(any());
        verify(videos, never()).recordingInProgress(any());
    }

    @Test
    void doesNothingWhenObsIsNotRecording() {
        when(streams.get(streamId)).thenReturn(stream(true, null, null));
        highlightAtMoment();
        when(videos.recordingInProgress(MOMENT)).thenReturn(Optional.empty());

        clipper.clipNow(event);

        verify(streams, never()).attachRecording(any(), any(), any());
        verify(clips, never()).createForHighlight(any());
    }

    @Test
    void waitsUntilTheEndOfTheClipIsRecorded() {
        // The clip ends 5 s after the moment: OBS must have written it before FFmpeg reads the file.
        assertThat(ObsAutoClipper.DELAY).isGreaterThanOrEqualTo(Duration.ofSeconds(15));
    }
}
