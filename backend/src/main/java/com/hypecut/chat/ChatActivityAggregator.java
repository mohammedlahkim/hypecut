package com.hypecut.chat;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Counts chat activity per stream over fixed time windows (5 seconds).
 * <p>
 * Keyed by the stream's id, not the channel name: "xqc" on Twitch and "xqc" on Kick are two different streams.
 * <p>
 * Several threads use this class at the same time: the chat threads (Twitch WebSocket, Kick webhooks...) call
 * {@link #record} for every message, and the scheduler thread (HypeMonitor) calls {@link #drain} every 5 s.
 * {@code synchronized} makes them take turns, so no message is lost or counted twice.
 */
@Component
public class ChatActivityAggregator {

    /** Length of a window. Public: the hype module drains the aggregator at this pace. */
    public static final int WINDOW_SECONDS = 5;

    /** Current (unfinished) window of each stream. */
    private final Map<UUID, Window> windows = new HashMap<>();

    /** Called for every chat message of a monitored stream. */
    public synchronized void record(UUID streamId, ChatMessage message) {
        windows.computeIfAbsent(streamId, id -> new Window(message.channel())).add(message);
    }

    /** Closes the current windows: returns their totals and starts new, empty ones. */
    public synchronized List<StreamActivity> drain() {
        List<StreamActivity> result = new ArrayList<>();
        windows.forEach((streamId, window) -> result.add(new StreamActivity(
                streamId, window.channel, window.messages, window.chatters.size(), WINDOW_SECONDS)));
        windows.clear();
        return result;
    }

    /** Running totals of one stream during the current window. */
    private static final class Window {
        private final String channel;
        private int messages;
        private final Set<String> chatters = new HashSet<>(); // a Set ignores duplicates → unique chatters

        Window(String channel) {
            this.channel = channel;
        }

        void add(ChatMessage message) {
            messages++;
            chatters.add(message.user());
        }
    }

    /** Totals of one finished window. {@code channel} is only a readable label for logs and the UI. */
    public record StreamActivity(UUID streamId, String channel, int messages, int uniqueChatters, int windowSeconds) {

        public double messagesPerSecond() {
            return (double) messages / windowSeconds;
        }
    }
}
