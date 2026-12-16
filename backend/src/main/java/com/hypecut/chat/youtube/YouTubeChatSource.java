package com.hypecut.chat.youtube;

import com.hypecut.chat.ChatMessage;
import com.hypecut.chat.ChatSource;
import com.hypecut.stream.Platform;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.time.Instant;
import java.util.function.Consumer;

/**
 * YouTube live chat. Third way of reading a chat:
 * Twitch = we keep a connection open (WebSocket), Kick = Kick calls us (webhooks), YouTube = we ASK
 * again and again ("polling"), at the pace YouTube tells us (pollingIntervalMillis).
 * <p>
 * One virtual thread per watched video: cheap, and a simple loop is easy to read.
 */
@Component
public class YouTubeChatSource implements ChatSource {

    private static final Logger log = LoggerFactory.getLogger(YouTubeChatSource.class);
    private static final Duration RETRY_AFTER_ERROR = Duration.ofSeconds(30);

    private final YouTubeApiClient api;
    private final Duration minPollInterval;

    public YouTubeChatSource(YouTubeApiClient api, YouTubeProperties properties) {
        this.api = api;
        this.minPollInterval = properties.minPollInterval();
    }

    @Override
    public Platform platform() {
        return Platform.YOUTUBE;
    }

    /** {@code channel} is the video id. Fails at once (400) if the video is not live. */
    @Override
    public ChatSubscription subscribe(String videoId, Consumer<ChatMessage> onMessage) {
        String liveChatId = api.liveChatId(videoId);
        Poller poller = new Poller(videoId, liveChatId, onMessage);
        Thread thread = Thread.ofVirtual().name("youtube-chat-" + videoId).start(poller);
        return () -> {
            poller.running = false;
            thread.interrupt(); // wakes it up if it is sleeping between two polls
        };
    }

    private final class Poller implements Runnable {

        private final String videoId;
        private final String liveChatId;
        private final Consumer<ChatMessage> onMessage;
        private volatile boolean running = true;

        Poller(String videoId, String liveChatId, Consumer<ChatMessage> onMessage) {
            this.videoId = videoId;
            this.liveChatId = liveChatId;
            this.onMessage = onMessage;
        }

        @Override
        public void run() {
            log.info("Reading YouTube chat of video {}", videoId);
            String pageToken = null;
            boolean first = true;
            while (running) {
                try {
                    YouTubeApiClient.ChatPage page = api.messages(liveChatId, pageToken);
                    // The first answer contains the recent backlog: counting it would fake a huge burst.
                    if (!first && page.items() != null) {
                        Instant now = Instant.now();
                        page.items().forEach(item -> onMessage.accept(new ChatMessage(videoId,
                                item.authorDetails() == null ? "?" : item.authorDetails().displayName(),
                                item.snippet() == null ? "" : item.snippet().displayMessage(), now)));
                    }
                    first = false;
                    pageToken = page.nextPageToken();
                    if (page.offlineAt() != null) {
                        log.info("YouTube live {} has ended", videoId);
                        return;
                    }
                    sleep(Duration.ofMillis(Math.max(page.pollingIntervalMillis(), minPollInterval.toMillis())));
                } catch (RestClientResponseException e) {
                    int status = e.getStatusCode().value();
                    if (status == 403 || status == 404) { // chat ended / disabled, or daily quota used up
                        log.warn("Stop reading YouTube chat of {}: {} {}", videoId, status, e.getResponseBodyAsString());
                        return;
                    }
                    log.warn("YouTube chat error for {} ({}), retrying in 30 s", videoId, status);
                    sleepQuietly();
                } catch (InterruptedException e) {
                    return; // close() was called
                } catch (RuntimeException e) {
                    log.warn("YouTube chat error for {}: {}, retrying in 30 s", videoId, e.getMessage());
                    sleepQuietly();
                }
            }
        }

        private void sleep(Duration duration) throws InterruptedException {
            if (running) {
                Thread.sleep(duration);
            }
        }

        private void sleepQuietly() {
            try {
                sleep(RETRY_AFTER_ERROR);
            } catch (InterruptedException e) {
                running = false;
            }
        }
    }
}
