package com.hypecut.chat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class IrcLineParserTests {

    private static final Instant NOW = Instant.parse("2026-12-16T16:00:00Z");

    @Test
    void extractsChannelUserAndText() {
        String line = ":some_user!some_user@some_user.tmi.twitch.tv PRIVMSG #kamet0 :KEKW nice play";

        assertThat(IrcLineParser.parsePrivmsg(line, NOW))
                .contains(new ChatMessage("kamet0", "some_user", "KEKW nice play", NOW));
    }

    @Test
    void keepsColonsInsideTheText() {
        String line = ":bob!bob@bob.tmi.twitch.tv PRIVMSG #kamet0 :score: 2 - 1 :)";

        assertThat(IrcLineParser.parsePrivmsg(line, NOW))
                .map(ChatMessage::text)
                .contains("score: 2 - 1 :)");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "PING :tmi.twitch.tv",
            ":tmi.twitch.tv 001 justinfan12345 :Welcome, GLHF!",
            ":justinfan12345!justinfan12345@justinfan12345.tmi.twitch.tv JOIN #kamet0",
            "garbage",
    })
    void ignoresLinesThatAreNotChatMessages(String line) {
        assertThat(IrcLineParser.parsePrivmsg(line, NOW)).isEmpty();
    }
}
