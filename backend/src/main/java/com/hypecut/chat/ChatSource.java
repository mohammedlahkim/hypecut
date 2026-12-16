package com.hypecut.chat;

import com.hypecut.stream.Platform;

import java.util.function.Consumer;

/**
 * A platform we can read live chat from (Twitch, Kick...).
 * <p>
 * The rest of the application only knows this interface: adding a platform = adding one implementation,
 * without touching the aggregator, the hype detector or the API.
 */
public interface ChatSource {

    /** Which platform this source handles. */
    Platform platform();

    /**
     * Starts receiving the chat of {@code channel}. Every message is passed to {@code onMessage}.
     * The returned subscription stops it.
     */
    ChatSubscription subscribe(String channel, Consumer<ChatMessage> onMessage);

    /** A running chat connection. */
    @FunctionalInterface
    interface ChatSubscription extends AutoCloseable {
        @Override
        void close(); // no checked exception: stopping a chat must never fail loudly
    }
}
