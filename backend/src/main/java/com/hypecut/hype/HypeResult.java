package com.hypecut.hype;

import java.time.Instant;
import java.util.UUID;

/** The verdict for one 5 s window of one stream. Also what the dashboard receives live. */
public record HypeResult(
        UUID streamId,
        String channel,         // readable label, e.g. "kamet0"
        Instant at,
        int score,              // 0 = usual activity, 100 = 4x usual or more
        int messages,
        double avgMessages,     // usual messages per window (last 2 min)
        int uniqueChatters,
        double avgChatters,     // usual chatters per window (last 2 min)
        boolean warmingUp,      // not enough history yet to judge
        boolean highlight,      // this moment deserves a clip
        int reactions,          // people laughing or amazed
        int clipCalls,          // people asking for a clip
        boolean raid            // viewers just arrived from another channel: not a moment
) {

    public HypeResult(UUID streamId, String channel, Instant at, int score, int messages, double avgMessages,
                      int uniqueChatters, double avgChatters, boolean warmingUp, boolean highlight) {
        this(streamId, channel, at, score, messages, avgMessages, uniqueChatters, avgChatters, warmingUp, highlight, 0, 0, false);
    }
}
