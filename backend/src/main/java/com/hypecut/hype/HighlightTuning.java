package com.hypecut.hype;

import com.hypecut.stream.StreamDeletedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Learns from the thumbs up / down: the score a moment needs on each stream.
 * <p>
 * It tries 50, 55 ... 75 and keeps the one that would have kept the most good moments and dropped the most bad ones.
 * Only the last {@link #MEMORY} ratings count, so an old mistake is forgotten.
 */
@Component
public class HighlightTuning {

    /** Fewer ratings than this say nothing yet. */
    static final int MIN_RATINGS = 5;
    static final int MEMORY = 30;
    private static final int STRICTEST = 75;

    private final HighlightRepository repository;
    private final Map<UUID, Tuning> known = new ConcurrentHashMap<>();

    HighlightTuning(HighlightRepository repository) {
        this.repository = repository;
    }

    /**
     * @param score   a moment is a highlight from this score on this stream
     * @param ratings how many ratings were used
     */
    public record Tuning(int score, int ratings) {
    }

    /** Remembered: asked every 5 seconds for each stream. */
    public Tuning of(UUID streamId) {
        return known.computeIfAbsent(streamId, id ->
                learn(repository.findTop30ByStreamIdAndGoodIsNotNullAndManualFalseOrderByDetectedAtDesc(id)));
    }

    void ratingsChanged(UUID streamId) {
        known.remove(streamId);
    }

    @EventListener
    void onStreamDeleted(StreamDeletedEvent event) {
        known.remove(event.streamId());
    }

    static Tuning learn(List<Highlight> rated) {
        int best = HypeDetector.HIGHLIGHT_SCORE;
        if (rated.size() >= MIN_RATINGS) {
            int bestBalance = Integer.MIN_VALUE;
            for (int score = HypeDetector.HIGHLIGHT_SCORE; score <= STRICTEST; score += 5) {
                int from = score;
                int balance = rated.stream().filter(h -> h.getHypeScore() >= from).mapToInt(h -> h.getGood() ? 1 : -1).sum();
                if (balance > bestBalance) { // equal: the lower score, which misses fewer moments
                    bestBalance = balance;
                    best = score;
                }
            }
        }
        return new Tuning(best, rated.size());
    }
}
