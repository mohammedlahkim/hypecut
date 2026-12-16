package com.hypecut.hype;

import com.hypecut.chat.ChatActivityAggregator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;

/**
 * Every 5 seconds: takes the chat counters of the window that just ended, scores them, logs the result,
 * and saves highlights to the database.
 * The chat package only counts; deciding what is "hype" belongs here.
 */
@Component
class HypeMonitor {

    private static final Logger log = LoggerFactory.getLogger(HypeMonitor.class);

    private final ChatActivityAggregator aggregator;
    private final HighlightService highlightService;
    private final HypeDetector detector = new HypeDetector();

    HypeMonitor(ChatActivityAggregator aggregator, HighlightService highlightService) {
        this.aggregator = aggregator;
        this.highlightService = highlightService;
    }

    @Scheduled(fixedRate = ChatActivityAggregator.WINDOW_SECONDS * 1000)
    void evaluateWindow() {
        Instant now = Instant.now();
        for (ChatActivityAggregator.ChannelActivity activity : aggregator.drain()) {
            HypeResult result = detector.evaluate(activity, now);
            log.info("#{} | {} msgs (usual {}) | {} chatters (usual {}) | hype {}/100{}",
                    result.channel(), result.messages(), "%.0f".formatted(result.avgMessages()),
                    result.uniqueChatters(), "%.0f".formatted(result.avgChatters()), result.score(),
                    result.warmingUp() ? " (warming up)" : "");
            if (result.highlight()) {
                LocalTime time = LocalTime.ofInstant(result.at(), ZoneId.systemDefault()).truncatedTo(ChronoUnit.SECONDS);
                log.info(">>> HIGHLIGHT on #{} at {} - hype {}/100 <<<", result.channel(), time, result.score());
                save(result);
            }
        }
    }

    /** A database problem must not stop the monitor: log it and keep watching the chat. */
    private void save(HypeResult result) {
        try {
            HighlightResponse saved = highlightService.record(result);
            log.info("Highlight saved: GET /api/streams/{}/highlights", saved.streamId());
        } catch (RuntimeException e) {
            log.error("Could not save highlight of #{}", result.channel(), e);
        }
    }
}
