package com.hypecut.hype;

import com.hypecut.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Full path: a detected highlight is saved in PostgreSQL, then read back through the REST API. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class HighlightApiIntegrationTests {

    @Autowired
    private HighlightService service;

    @Autowired
    private MockMvcTester mvc;

    @Test
    void highlightsAreSavedAndListedInTimeOrder() {
        String channel = "channel_" + UUID.randomUUID().toString().substring(0, 8);
        Instant first = Instant.parse("2026-12-16T20:00:00Z");

        // Saved out of order on purpose: the API must sort them.
        HighlightResponse later = service.record(highlight(channel, first.plusSeconds(60), 80));
        HighlightResponse earlier = service.record(highlight(channel, first, 67));

        assertThat(later.streamId()).as("both highlights belong to the same auto-registered stream")
                .isEqualTo(earlier.streamId());

        assertThat(mvc.get().uri("/api/streams/{id}/highlights", earlier.streamId()))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$[*].hypeScore", scores -> assertThat(scores).asList().containsExactly(67, 80))
                .hasPathSatisfying("$[0].detectedAt", at -> assertThat(at).asString().isEqualTo("2026-12-16T20:00:00Z"));
    }

    @Test
    void theAutoRegisteredStreamIsALiveTwitchStream() {
        String channel = "channel_" + UUID.randomUUID().toString().substring(0, 8);

        UUID streamId = service.record(highlight(channel, Instant.now(), 70)).streamId();

        assertThat(mvc.get().uri("/api/streams/{id}", streamId))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.platform", p -> assertThat(p).asString().isEqualTo("TWITCH"))
                .hasPathSatisfying("$.sourceType", s -> assertThat(s).asString().isEqualTo("LIVE"))
                .hasPathSatisfying("$.externalId", id -> assertThat(id).asString().isEqualTo(channel));
    }

    @Test
    void unknownStreamReturns404() {
        assertThat(mvc.get().uri("/api/streams/{id}/highlights", UUID.randomUUID())).hasStatus(404);
    }

    private static HypeResult highlight(String channel, Instant at, int score) {
        return new HypeResult(channel, at, score, 120, 40.0, 90, 30.0, false, true);
    }
}
