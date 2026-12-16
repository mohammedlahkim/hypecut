package com.hypecut.chat;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Instant;
import java.util.Locale;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;

/**
 * Reads the chat of one Twitch channel, live, and logs every message.
 * <p>
 * Twitch chat speaks IRC (a text protocol: one command per line) carried inside a WebSocket
 * (a connection that stays open, so Twitch can push each message the moment it is written).
 * We log in anonymously, so no Twitch API key is needed to READ a public chat.
 */
public class TwitchChatClient implements WebSocket.Listener {

    private static final Logger log = LoggerFactory.getLogger(TwitchChatClient.class);
    private static final URI TWITCH_IRC = URI.create("wss://irc-ws.chat.twitch.tv:443");

    /** A WebSocket message can arrive in several pieces: we glue them here until the last one. */
    private final StringBuilder buffer = new StringBuilder();
    private final Consumer<ChatMessage> onMessage;
    private WebSocket webSocket;

    /** @param onMessage what to do with each chat message (here: give it to the aggregator) */
    public TwitchChatClient(Consumer<ChatMessage> onMessage) {
        this.onMessage = onMessage;
    }

    // ---------------------------------------------------------------- 1. Connect

    public void connect(String channel) {
        // Open the WebSocket. "this" = this class receives the events (onText, onClose...).
        // buildAsync() returns immediately; join() waits until the connection is really open.
        webSocket = HttpClient.newHttpClient()
                .newWebSocketBuilder()
                .buildAsync(TWITCH_IRC, this)
                .join();

        // "justinfan" + any number = Twitch's anonymous, read-only login.
        send("NICK justinfan" + ThreadLocalRandom.current().nextInt(10_000, 100_000));
        send("JOIN #" + channel.toLowerCase(Locale.ROOT));
        log.info("Connecting to Twitch chat #{}", channel);
    }

    /** Politely closes the connection (we don't wait for Twitch's answer). */
    public void close() {
        if (webSocket != null) {
            webSocket.sendClose(WebSocket.NORMAL_CLOSURE, "bye");
        }
    }

    // ---------------------------------------------------------------- 2. Receive

    @Override
    public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
        buffer.append(data);
        if (last) {
            // One WebSocket message can hold several IRC lines, separated by "\r\n".
            for (String line : buffer.toString().split("\r\n")) {
                if (!line.isBlank()) {
                    handleLine(line);
                }
            }
            buffer.setLength(0); // empty the buffer for the next message
        }
        ws.request(1); // "I'm ready for the next message" — without it, we would receive nothing more
        return null;
    }

    // ---------------------------------------------------------------- 3. Understand one line

    private void handleLine(String line) {
        if (line.startsWith("PING")) {
            // Twitch checks we are still alive (~every 5 min). No PONG = disconnected.
            send("PONG" + line.substring(4));
            log.debug("Answered {}", line);
        } else if (line.contains(" PRIVMSG ")) {
            IrcLineParser.parsePrivmsg(line, Instant.now()).ifPresent(message -> {
                log.debug("[{}] {}", message.user(), message.text()); // debug: hidden by default, too noisy
                onMessage.accept(message); // hand the message to whoever is interested (the aggregator)
            });
        } else if (line.contains(" 001 ")) {
            log.info("Logged in to Twitch chat"); // 001 = IRC "welcome" code
        } else {
            log.debug("Ignored: {}", line); // JOIN confirmations, user list, etc.
        }
    }

    // ---------------------------------------------------------------- 4. Send & errors

    /** Only one send at a time is allowed, so we wait (join) for each one to finish. */
    private synchronized void send(String line) {
        webSocket.sendText(line, true).join();
    }

    @Override
    public CompletionStage<?> onClose(WebSocket ws, int statusCode, String reason) {
        log.warn("Twitch chat closed: {} {}", statusCode, reason);
        return null;
    }

    @Override
    public void onError(WebSocket ws, Throwable error) {
        log.error("Twitch chat error", error);
    }
}
