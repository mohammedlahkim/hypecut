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
        windows.forEach((streamId, window) -> result.add(window.close(streamId)));
        windows.clear();
        return result;
    }

    /** Running totals of one stream during the current window. */
    private static final class Window {

        /** One person writing more than this in 5 seconds is spamming: the rest is not counted. */
        private static final int MAX_PER_CHATTER = 3;
        /** The same long text from more people than this is copy-paste: the rest is not counted. */
        private static final int MAX_COPIES = 3;
        private static final int COPY_PASTE_WORDS = 4;

        private final String channel;
        private int messages;
        private final Map<String, Integer> chatters = new HashMap<>(); // who wrote, and how many messages
        private final Set<String> reacting = new HashSet<>();
        private final Set<String> askingForClip = new HashSet<>();
        private final Map<String, Set<String>> copies = new HashMap<>(); // long text → who wrote it
        private boolean raid;

        Window(String channel) {
            this.channel = channel;
        }

        void add(ChatMessage message) {
            String user = message.user();
            String text = message.text() == null ? "" : message.text();
            if (ChatText.isNoise(user, text) || isCopyPaste(user, text)) {
                return;
            }
            if (chatters.merge(user, 1, Integer::sum) > MAX_PER_CHATTER) {
                return;
            }
            messages++;
            if (ChatText.isReaction(text)) {
                reacting.add(user);
            }
            if (ChatText.isClipCall(text)) {
                askingForClip.add(user);
            }
        }

        private boolean isCopyPaste(String user, String text) {
            String normalized = ChatText.normalize(text);
            boolean raidText = ChatText.mentionsRaid(normalized);
            if (!raidText && (normalized.split(" ").length < COPY_PASTE_WORDS || ChatText.isReaction(normalized))) {
                return false; // "KEKW KEKW KEKW KEKW" from everyone is exactly what we look for
            }
            Set<String> authors = copies.computeIfAbsent(normalized, key -> new HashSet<>());
            authors.add(user);
            boolean copied = authors.size() > MAX_COPIES;
            raid |= copied && raidText;
            return copied;
        }

        StreamActivity close(UUID streamId) {
            return new StreamActivity(streamId, channel, messages, chatters.size(), WINDOW_SECONDS,
                    reacting.size(), askingForClip.size(), raid);
        }
    }

    /**
     * Totals of one finished window. {@code channel} is only a readable label for logs and the UI.
     *
     * @param reactions how many people laughed or were amazed
     * @param clipCalls how many people wrote "clip it"
     * @param raid      another streamer just sent their viewers here
     */
    public record StreamActivity(UUID streamId, String channel, int messages, int uniqueChatters, int windowSeconds,
                                 int reactions, int clipCalls, boolean raid) {

        public StreamActivity(UUID streamId, String channel, int messages, int uniqueChatters, int windowSeconds) {
            this(streamId, channel, messages, uniqueChatters, windowSeconds, 0, 0, false);
        }

        public double messagesPerSecond() {
            return (double) messages / windowSeconds;
        }

        /** Part of the chat that is reacting, from 0 to 1. */
        public double reactionShare() {
            return uniqueChatters == 0 ? 0 : (double) reactions / uniqueChatters;
        }
    }
}
