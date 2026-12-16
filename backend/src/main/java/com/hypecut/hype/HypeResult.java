package com.hypecut.hype;

import java.time.Instant;

/** The verdict for one 5 s window of one channel. */
public record HypeResult(
        String channel,
        Instant at,
        int score,              // 0 = usual activity, 100 = 4x usual or more
        int messages,
        double avgMessages,     // usual messages per window (last 2 min)
        int uniqueChatters,
        double avgChatters,     // usual chatters per window (last 2 min)
        boolean warmingUp,      // not enough history yet to judge
        boolean highlight       // this moment deserves a clip
) {
}
