package com.hypecut.hype;

import com.hypecut.chat.ChatActivityAggregator.StreamActivity;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Simulates a chat window by window: usual activity, then spikes. Pure unit test, no Spring. */
class HypeDetectorTests {

    private static final UUID BIG = UUID.randomUUID();
    private static final UUID SMALL = UUID.randomUUID();

    private final HypeDetector detector = new HypeDetector();
    private Instant now = Instant.parse("2026-12-16T20:00:00Z");

    @Test
    void doesNotJudgeBeforeKnowingWhatIsNormal() {
        HypeResult first = window(500, 300); // huge, but we have no history yet

        assertThat(first.warmingUp()).isTrue();
        assertThat(first.score()).isZero();
        assertThat(first.highlight()).isFalse();
    }

    @Test
    void usualActivityScoresZero() {
        usualActivity(); // 40 messages, 30 chatters per window

        HypeResult result = window(40, 30);

        assertThat(result.score()).isZero();
        assertThat(result.highlight()).isFalse();
    }

    @Test
    void threeTimesMoreMessagesAndChattersIsAHighlight() {
        usualActivity();

        HypeResult spike = window(120, 90); // x3 on both signals → (3-1)/(4-1) = 67

        assertThat(spike.score()).isEqualTo(67);
        assertThat(spike.highlight()).isTrue();
    }

    @Test
    void fourTimesUsualOrMoreIsCappedAt100() {
        usualActivity();

        assertThat(window(400, 300).score()).isEqualTo(100);
    }

    @Test
    void aLaughingChatScoresHigher() {
        usualActivity();
        HypeResult arguing = spike(100, 75, 0, 0); // x2.5 → 50
        HypeResult laughing = new HypeDetectorTests().laughing();
        assertThat(arguing.score()).isEqualTo(50);
        assertThat(laughing.score()).isEqualTo(75);
    }

    private HypeResult laughing() {
        usualActivity();
        return spike(100, 75, 60, 0);
    }

    @Test
    void askingForAClipHelpsButNotInACalmChat() {
        usualActivity();
        assertThat(spike(40, 30, 30, 10).score()).isZero(); // everyone laughs as usual: nothing happened
        assertThat(spike(70, 52, 0, 3).score()).isGreaterThan(spike(70, 52, 0, 2).score());
    }

    @Test
    void aRaidIsNotAMomentAndNothingIsForOneMinute() {
        usualActivity();
        HypeResult raid = detector.evaluate(new StreamActivity(BIG, "big", 400, 300, 5, 0, 0, true), now);
        assertThat(raid.raid()).isTrue();
        assertThat(raid.highlight()).isFalse();
        now = now.plusSeconds(55);
        assertThat(detector.evaluate(new StreamActivity(BIG, "big", 900, 800, 5), now).highlight()).isFalse();
        now = now.plusSeconds(5);
        assertThat(detector.evaluate(new StreamActivity(BIG, "big", 900, 800, 5), now).highlight()).isTrue();
    }

    @Test
    void aStricterStreamNeedsAHigherScore() {
        usualActivity();
        StreamActivity spike = new StreamActivity(BIG, "big", 120, 90, 5); // 67
        assertThat(detector.evaluate(spike, now, 70).highlight()).isFalse();
    }

    private HypeResult spike(int messages, int chatters, int reactions, int clipCalls) {
        now = now.plusSeconds(5);
        return detector.evaluate(new StreamActivity(BIG, "big", messages, chatters, 5, reactions, clipCalls, false), now);
    }

    @Test
    void oneSpammerIsNotHype() {
        usualActivity();

        HypeResult spam = window(160, 30); // messages x4 but the same 30 people → sqrt(4 x 1) = 2 → 33

        assertThat(spam.score()).isEqualTo(33);
        assertThat(spam.highlight()).isFalse();
    }

    @Test
    void tinyChatsNeverTriggerHighlights() {
        for (int i = 0; i < HypeDetector.WARMUP_WINDOWS; i++) {
            window(1, 1);
        }

        HypeResult result = window(6, 6); // x6, but only 6 messages

        assertThat(result.score()).isEqualTo(100);
        assertThat(result.highlight()).isFalse();
    }

    @Test
    void sameMomentIsReportedOnlyOnceThenAgainAfterCooldown() {
        usualActivity();

        assertThat(window(160, 120).highlight()).isTrue();   // t+0 s  : highlight
        assertThat(window(160, 120).highlight()).isFalse();  // t+5 s  : still the same moment
        for (int i = 0; i < 4; i++) {
            window(40, 30);                                  // t+10..25 s: calm again
        }
        assertThat(window(400, 300).highlight()).isTrue();   // t+30 s : a new moment
    }

    @Test
    void streamsAreJudgedIndependently() {
        usualActivity();
        for (int i = 0; i < HypeDetector.WARMUP_WINDOWS; i++) {
            detector.evaluate(new StreamActivity(SMALL, "small", 12, 10, 5), now);
        }

        // 40 messages is normal for "big" but x3 for "small"
        HypeResult small = detector.evaluate(new StreamActivity(SMALL, "small", 36, 30, 5), now);

        assertThat(small.highlight()).isTrue();
    }

    private void usualActivity() {
        for (int i = 0; i < HypeDetector.WARMUP_WINDOWS; i++) {
            window(40, 30);
        }
    }

    /** One 5 s window of the "big" stream; the clock moves forward 5 s each time. */
    private HypeResult window(int messages, int chatters) {
        HypeResult result = detector.evaluate(new StreamActivity(BIG, "big", messages, chatters, 5), now);
        now = now.plusSeconds(5);
        return result;
    }
}
