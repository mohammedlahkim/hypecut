package com.hypecut.twitch;

import com.hypecut.hype.HighlightDetectedEvent;
import com.hypecut.hype.HighlightResponse;
import com.hypecut.hype.HighlightService;
import com.hypecut.stream.Platform;
import com.hypecut.stream.SourceType;
import com.hypecut.stream.StreamResponse;
import com.hypecut.stream.StreamService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.web.client.RestClientResponseException;

import java.util.UUID;

/**
 * When a highlight is detected on a live Twitch channel, asks Twitch for a clip RIGHT AWAY:
 * a Twitch clip captures the last seconds of the live broadcast, so it must happen while the moment is fresh.
 * <p>
 * AFTER_COMMIT: the highlight row exists for sure. @Async: the hype thread never waits for Twitch.
 */
@Component
class TwitchAutoClipper {

    private static final Logger log = LoggerFactory.getLogger(TwitchAutoClipper.class);

    private final TwitchAccountService accounts;
    private final TwitchClipService clips;
    private final StreamService streams;
    private final HighlightService highlights;

    TwitchAutoClipper(TwitchAccountService accounts, TwitchClipService clips, StreamService streams, HighlightService highlights) {
        this.accounts = accounts;
        this.clips = clips;
        this.streams = streams;
        this.highlights = highlights;
    }

    @Async(TwitchConfig.TWITCH_EXECUTOR)
    @TransactionalEventListener(fallbackExecution = true)
    void onHighlight(HighlightDetectedEvent event) {
        StreamResponse stream = streams.get(event.streamId());
        UUID owner = streams.ownerOf(event.streamId()); // clipped with the Twitch account of whoever watches it
        if (stream.platform() != Platform.TWITCH || stream.sourceType() != SourceType.LIVE) {
            return;
        }
        HighlightResponse highlight = highlights.get(event.highlightId());
        boolean wanted = highlight.manual() ? accounts.canClip(owner)
                : accounts.autoClipEnabled(owner) && stream.momentAction().clips(highlight.hypeScore());
        if (!wanted) {
            return;
        }
        try {
            String url = clips.clip(owner, stream.externalId());
            highlights.attachTwitchClip(event.highlightId(), url);
            log.info("Twitch clip of #{}: {}", stream.externalId(), url);
        } catch (RestClientResponseException e) {
            // e.g. 404 = channel offline, 403 = the streamer disabled clips
            fail(event, stream, "Twitch refused (%d): %s".formatted(e.getStatusCode().value(), e.getResponseBodyAsString()));
        } catch (RuntimeException e) {
            fail(event, stream, e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage());
        }
    }

    private void fail(HighlightDetectedEvent event, StreamResponse stream, String reason) {
        log.warn("No Twitch clip for #{}: {}", stream.externalId(), reason);
        highlights.twitchClipFailed(event.highlightId(), reason);
    }
}
