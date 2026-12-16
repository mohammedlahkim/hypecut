package com.hypecut.chat;

import com.hypecut.chat.ChatActivityAggregator.StreamActivity;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class ChatActivityAggregatorTests {

    private static final UUID TWITCH_XQC = UUID.randomUUID();
    private static final UUID KICK_XQC = UUID.randomUUID();

    private final ChatActivityAggregator aggregator = new ChatActivityAggregator();

    @Test
    void countsMessagesAndUniqueChattersPerStream() {
        record(TWITCH_XQC, "alice");
        record(TWITCH_XQC, "alice"); // same person twice: 2 messages, 1 chatter
        record(TWITCH_XQC, "bob");
        record(KICK_XQC, "carol");   // same channel name, other platform: another stream

        assertThat(aggregator.drain()).containsExactlyInAnyOrder(
                new StreamActivity(TWITCH_XQC, "xqc", 3, 2, 5),
                new StreamActivity(KICK_XQC, "xqc", 1, 1, 5));
    }

    @Test
    void drainStartsAFreshWindow() {
        record(TWITCH_XQC, "alice");
        aggregator.drain();

        assertThat(aggregator.drain()).isEmpty(); // nothing new since the last drain
    }

    @Test
    void messagesPerSecondIsMessagesDividedByWindowLength() {
        assertThat(new StreamActivity(TWITCH_XQC, "xqc", 42, 31, 5).messagesPerSecond()).isEqualTo(8.4);
    }

    private void record(UUID streamId, String user) {
        aggregator.record(streamId, new ChatMessage("xqc", user, "hi", Instant.now()));
    }
}
