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

    @Test
    void countsWhoReactsAndWhoAsksForAClip() {
        say("a", "KEKW");
        say("a", "LOL");            // same person
        say("b", "hahaha no way");
        say("c", "CLIP IT");        // also a reaction
        say("d", "[emote:37221:KEKW]");
        say("e", "what game is this");
        assertThat(aggregator.drain()).containsExactly(new StreamActivity(TWITCH_XQC, "xqc", 6, 5, 5, 4, 1, false));
    }

    @Test
    void ignoresCommandsVotesBotsAndSpam() {
        say("a", "!join");
        say("b", "1");
        say("Nightbot", "Follow the stream");
        for (int i = 0; i < 20; i++) say("spammer", "look at me " + i);
        assertThat(aggregator.drain()).containsExactly(new StreamActivity(TWITCH_XQC, "xqc", 3, 1, 5));
    }

    @Test
    void recognizesARaidButNotPeopleTalkingAboutRaids() {
        say("a", "should we raid the dragon tonight");
        say("b", "raid is at 9");
        say("c", "i love this raid");
        say("d", "what raid");
        assertThat(aggregator.drain().getFirst().raid()).isFalse();

        for (int i = 0; i < 30; i++) say("viewer" + i, "🔥 BOB RAID 🔥 BOB  raid");
        assertThat(aggregator.drain()).containsExactly(new StreamActivity(TWITCH_XQC, "xqc", 3, 3, 5, 3, 0, true));
    }

    @Test
    void wordsThatOnlyLookLikeReactionsAreNot() {
        for (String text : new String[]{"lollipop", "nice weather", "was that a clip from yesterday", "eggs", "wwii history"}) {
            assertThat(ChatText.isReaction(text)).as(text).isFalse();
        }
        for (String text : new String[]{"W", "wwww", "looool", "mdrrr", "PTDR", "xD", "clip ça", "clippez!", "Clip!", "💀"}) {
            assertThat(ChatText.isReaction(text)).as(text).isTrue();
        }
    }

    private void say(String user, String text) {
        aggregator.record(TWITCH_XQC, new ChatMessage("xqc", user, text, Instant.now()));
    }

    private void record(UUID streamId, String user) {
        aggregator.record(streamId, new ChatMessage("xqc", user, "hi", Instant.now()));
    }
}
