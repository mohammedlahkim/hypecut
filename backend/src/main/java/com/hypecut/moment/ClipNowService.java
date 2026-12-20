package com.hypecut.moment;

import com.hypecut.clip.VideoLibrary;
import com.hypecut.hype.HighlightResponse;
import com.hypecut.hype.HighlightService;
import com.hypecut.shared.error.ConflictException;
import com.hypecut.stream.Platform;
import com.hypecut.stream.SourceType;
import com.hypecut.stream.StreamResponse;
import com.hypecut.twitch.TwitchAccountService;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.UUID;

/** "Clip now": the user, not the chat, says that something just happened. */
@Service
public class ClipNowService {

    private final HighlightService highlights;
    private final VideoLibrary videos;
    private final TwitchAccountService twitch;

    ClipNowService(HighlightService highlights, VideoLibrary videos, TwitchAccountService twitch) {
        this.highlights = highlights;
        this.videos = videos;
        this.twitch = twitch;
    }

    /** Refuses when nothing is recording the stream: a moment without a video would be a broken promise. */
    public HighlightResponse clipNow(StreamResponse stream, UUID ownerId, boolean recorder) {
        Instant now = Instant.now();
        if (!recorder && !obsIsRecording(stream, now) && !twitchCanClip(stream, ownerId)) {
            throw new ConflictException(stream.obsAutoClip()
                    ? "OBS is not recording into the videos folder. Start its recording, or press Record this stream."
                    : "Nothing is recording this stream. Press Record this stream first, then Clip now.");
        }
        return highlights.recordManual(stream.id(), now);
    }

    private boolean obsIsRecording(StreamResponse stream, Instant now) {
        return stream.obsAutoClip() && videos.recordingInProgress(now).isPresent();
    }

    private boolean twitchCanClip(StreamResponse stream, UUID ownerId) {
        return stream.platform() == Platform.TWITCH && stream.sourceType() == SourceType.LIVE && twitch.canClip(ownerId);
    }
}
