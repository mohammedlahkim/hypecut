package com.hypecut.hype;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** The score a stream needs, learned from the thumbs up and down. */
class HighlightTuningTests {

    private final List<Highlight> rated = new ArrayList<>();

    @Test
    void doesNotMoveBeforeFiveRatings() {
        rate(false, 52, 53, 54, 55);
        assertThat(HighlightTuning.learn(rated).score()).isEqualTo(50);
    }

    @Test
    void dropsTheScoresTheUserDislikes() {
        rate(false, 51, 54, 58);
        rate(true, 62, 80, 95);
        assertThat(HighlightTuning.learn(rated)).isEqualTo(new HighlightTuning.Tuning(60, 6));
    }

    @Test
    void staysAtFiftyWhenTheSmallMomentsAreGood() {
        rate(true, 50, 55, 60, 90);
        rate(false, 85);
        assertThat(HighlightTuning.learn(rated).score()).isEqualTo(50);
    }

    @Test
    void neverAsksForMoreThanABigMoment() {
        rate(false, 60, 70, 80, 90, 100);
        assertThat(HighlightTuning.learn(rated).score()).isEqualTo(75);
    }

    private void rate(boolean good, int... scores) {
        for (int score : scores) {
            Highlight highlight = new Highlight(UUID.randomUUID(),
                    new HypeResult(UUID.randomUUID(), "x", Instant.now(), score, 50, 10, 30, 8, false, true));
            highlight.rate(good);
            rated.add(highlight);
        }
    }
}
