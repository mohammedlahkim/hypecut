package com.hypecut.chat;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Counts chat activity per channel over fixed time windows (5 seconds).
 * <p>
 * Two threads use this class at the same time:
 * the WebSocket thread calls {@link #record} for every message, and the scheduler thread
 * (HypeMonitor) calls {@link #drain} every 5 s. {@code synchronized} makes them take turns, so no message is lost or counted twice.
 */
@Component
public class ChatActivityAggregator {

    /** Length of a window. Public: the hype module drains the aggregator at this pace. */
    public static final int WINDOW_SECONDS = 5;

    /** Current (unfinished) window of each channel. */
    private final Map<String, Window> windows = new HashMap<>();

    /** Called for every chat message. */
    public synchronized void record(ChatMessage message) {
        windows.computeIfAbsent(message.channel(), channel -> new Window()).add(message);
    }

    /** Closes the current windows: returns their totals and starts new, empty ones. */
    public synchronized List<ChannelActivity> drain() {
        List<ChannelActivity> result = new ArrayList<>();
        windows.forEach((channel, window) ->
                result.add(new ChannelActivity(channel, window.messages, window.chatters.size(), WINDOW_SECONDS)));
        windows.clear();
        return result;
    }

    /** Running totals of one channel during the current window. */
    private static final class Window {
        private int messages;
        private final Set<String> chatters = new HashSet<>(); // a Set ignores duplicates → unique chatters

        void add(ChatMessage message) {
            messages++;
            chatters.add(message.user());
        }
    }

    /** Totals of one finished window. */
    public record ChannelActivity(String channel, int messages, int uniqueChatters, int windowSeconds) {

        public double messagesPerSecond() {
            return (double) messages / windowSeconds;
        }
    }
}
