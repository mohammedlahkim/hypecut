package com.hypecut.chat;

import java.time.Instant;
import java.util.Optional;

/**
 * Reads one raw IRC line from Twitch and, if it is a chat message, turns it into a {@link ChatMessage}.
 * Pure function (no network, no state): easy to unit test with fake lines.
 */
public final class IrcLineParser {

    private IrcLineParser() {
    }

    /**
     * Example input:
     * <pre>:some_user!some_user@some_user.tmi.twitch.tv PRIVMSG #channel :KEKW nice play</pre>
     * Returns empty for anything that is not a chat message (PING, welcome, JOIN...).
     */
    public static Optional<ChatMessage> parsePrivmsg(String line, Instant receivedAt) {
        int privmsg = line.indexOf(" PRIVMSG #");
        int bang = line.indexOf('!');
        if (!line.startsWith(":") || privmsg < 0 || bang < 0 || bang > privmsg) {
            return Optional.empty();
        }
        int channelStart = privmsg + " PRIVMSG #".length();
        int textSeparator = line.indexOf(" :", channelStart);
        if (textSeparator < 0) {
            return Optional.empty();
        }
        String user = line.substring(1, bang);                          // between ":" and "!"
        String channel = line.substring(channelStart, textSeparator);   // between "#" and " :"
        String text = line.substring(textSeparator + 2);                // after " :"
        return Optional.of(new ChatMessage(channel, user, text, receivedAt));
    }
}
