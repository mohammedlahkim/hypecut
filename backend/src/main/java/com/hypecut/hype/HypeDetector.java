package com.hypecut.hype;

import com.hypecut.chat.ChatActivityAggregator.StreamActivity;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Turns chat activity into a hype score (0-100) and decides when a moment is a highlight.
 * <p>
 * Idea: hype is not "a lot of messages", it is "a lot MORE messages than usual for this channel".
 * Each 5 s window is compared to the average of the previous 2 minutes of the same channel.
 * <p>
 * Not thread-safe on purpose: only the scheduler thread calls it.
 */
public class HypeDetector {

    static final int HISTORY_WINDOWS = 24;                    // 24 x 5 s = the last 2 minutes = "normal"
    static final int WARMUP_WINDOWS = 6;                      // need 30 s of history before judging
    static final double MAX_RATIO = 4.0;                      // 4x the usual activity = hype 100
    static final int HIGHLIGHT_SCORE = 50;                    // from this score, it is a highlight
    static final int MIN_MESSAGES = 10;                       // ignore tiny chats (3 messages instead of 1 is not hype)
    static final Duration COOLDOWN = Duration.ofSeconds(30);  // one highlight per moment, not one per window
    static final int BOOST_FROM = 25;                         // reactions only count when the chat also speeds up
    static final double MAX_REACTION_BOOST = 0.5;             // everyone reacting = a score up to 1.5 times higher
    static final int CLIP_CALLS = 3;                          // this many people asking for a clip...
    static final int CLIP_CALLS_BONUS = 15;                   // ...adds this to the score
    static final Duration RAID_PAUSE = Duration.ofSeconds(60); // hellos of a raid are not a moment

    private final Map<UUID, StreamHistory> histories = new HashMap<>();

    /** Scores one finished window, then adds it to the stream's history. */
    public HypeResult evaluate(StreamActivity current, Instant at) {
        return evaluate(current, at, HIGHLIGHT_SCORE);
    }

    /** @param highlightScore the score that makes a highlight on this stream (see HighlightTuning) */
    public HypeResult evaluate(StreamActivity current, Instant at, int highlightScore) {
        StreamHistory history = histories.computeIfAbsent(current.streamId(), id -> new StreamHistory());
        HypeResult result = history.score(current, at, highlightScore);
        history.remember(current);
        return result;
    }

    /** What we know about one stream: its recent windows and its last highlight. */
    private static final class StreamHistory {

        private final Deque<StreamActivity> recent = new ArrayDeque<>(); // oldest first, newest last
        private Instant lastHighlightAt;
        private Instant lastRaidAt;

        HypeResult score(StreamActivity current, Instant at, int highlightScore) {
            double avgMessages = recent.stream().mapToInt(StreamActivity::messages).average().orElse(0);
            double avgChatters = recent.stream().mapToInt(StreamActivity::uniqueChatters).average().orElse(0);

            boolean warmingUp = recent.size() < WARMUP_WINDOWS;
            double usualShare = recent.stream().mapToDouble(StreamActivity::reactionShare).average().orElse(0);
            int score = warmingUp ? 0 : withReactions(hypeScore(current, avgMessages, avgChatters), current, usualShare);

            if (current.raid()) {
                lastRaidAt = at;
            }
            boolean raid = lastRaidAt != null && at.isBefore(lastRaidAt.plus(RAID_PAUSE));

            boolean highlight = !warmingUp && !raid
                    && score >= highlightScore
                    && current.messages() >= MIN_MESSAGES
                    && (lastHighlightAt == null || !at.isBefore(lastHighlightAt.plus(COOLDOWN)));
            if (highlight) {
                lastHighlightAt = at;
            }
            return new HypeResult(current.streamId(), current.channel(), at, score, current.messages(), avgMessages,
                    current.uniqueChatters(), avgChatters, warmingUp, highlight,
                    current.reactions(), current.clipCalls(), raid);
        }

        void remember(StreamActivity current) {
            recent.addLast(current);
            if (recent.size() > HISTORY_WINDOWS) {
                recent.removeFirst(); // forget windows older than 2 minutes
            }
        }

        /** A chat that speeds up AND laughs is a better moment than one that speeds up to argue. */
        private static int withReactions(int score, StreamActivity current, double usualShare) {
            if (score < BOOST_FROM) {
                return score;
            }
            double boost = Math.clamp(current.reactionShare() - usualShare, 0, MAX_REACTION_BOOST);
            int bonus = current.clipCalls() >= CLIP_CALLS ? CLIP_CALLS_BONUS : 0;
            return Math.min(100, (int) Math.round(score * (1 + boost)) + bonus);
        }

        private static int hypeScore(StreamActivity current, double avgMessages, double avgChatters) {
            // How many times more than usual? (max(...,1) avoids dividing by zero on a silent channel)
            double messageRatio = current.messages() / Math.max(avgMessages, 1);
            double chatterRatio = current.uniqueChatters() / Math.max(avgChatters, 1);

            // Geometric mean: BOTH must rise. One spammer (messages x4, chatters x1) gives sqrt(4) = 2, not 2.5.
            double ratio = Math.sqrt(messageRatio * chatterRatio);

            // ratio 1 (normal) → 0, ratio 4 (MAX_RATIO) or more → 100
            double normalized = (ratio - 1) / (MAX_RATIO - 1);
            return (int) Math.round(Math.clamp(normalized, 0.0, 1.0) * 100);
        }
    }
}
