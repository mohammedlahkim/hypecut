package com.hypecut.chat;

import com.hypecut.chat.ChatActivityAggregator.ChannelActivity;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class ChatActivityAggregatorTests {

    private final ChatActivityAggregator aggregator = new ChatActivityAggregator();

    @Test
    void countsMessagesAndUniqueChattersPerChannel() {
        record("kamet0", "alice");
        record("kamet0", "alice"); // same person twice: 2 messages, 1 chatter
        record("kamet0", "bob");
        record("other", "carol");

        assertThat(aggregator.drain()).containsExactlyInAnyOrder(
                new ChannelActivity("kamet0", 3, 2, 5),
                new ChannelActivity("other", 1, 1, 5));
    }

    @Test
    void drainStartsAFreshWindow() {
        record("kamet0", "alice");
        aggregator.drain();

        assertThat(aggregator.drain()).isEmpty(); // nothing new since the last drain
    }

    @Test
    void messagesPerSecondIsMessagesDividedByWindowLength() {
        assertThat(new ChannelActivity("kamet0", 42, 31, 5).messagesPerSecond()).isEqualTo(8.4);
    }

    private void record(String channel, String user) {
        aggregator.record(new ChatMessage(channel, user, "hi", Instant.now()));
    }
}
