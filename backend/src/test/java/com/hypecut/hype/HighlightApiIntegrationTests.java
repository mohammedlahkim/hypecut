package com.hypecut.hype;

import com.hypecut.TestcontainersConfiguration;
import com.hypecut.stream.Platform;
import com.hypecut.stream.SourceType;
import com.hypecut.stream.StreamService;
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
    private StreamService streamService;

    @Autowired
    private MockMvcTester mvc;

    @Test
    void highlightsAreSavedAndListedInTimeOrder() {
        UUID streamId = newStream();
        Instant first = Instant.parse("2026-12-16T20:00:00Z");

        // Saved out of order on purpose: the API must sort them.
        service.record(highlight(streamId, first.plusSeconds(60), 80));
        service.record(highlight(streamId, first, 67));

        assertThat(mvc.get().uri("/api/streams/{id}/highlights", streamId))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$[*].hypeScore", scores -> assertThat(scores).asList().containsExactly(67, 80))
                .hasPathSatisfying("$[0].detectedAt", at -> assertThat(at).asString().isEqualTo("2026-12-16T20:00:00Z"));
    }

    @Test
    void unknownStreamReturns404() {
        assertThat(mvc.get().uri("/api/streams/{id}/highlights", UUID.randomUUID())).hasStatus(404);
    }

    @Test
    void liveFeedOfUnknownStreamReturns404() {
        assertThat(mvc.get().uri("/api/streams/{id}/hype/live", UUID.randomUUID())).hasStatus(404);
    }

    private UUID newStream() {
        return streamService.registerIfAbsent(Platform.TWITCH, SourceType.LIVE,
                "channel_" + UUID.randomUUID().toString().substring(0, 8));
    }

    private static HypeResult highlight(UUID streamId, Instant at, int score) {
        return new HypeResult(streamId, "some_channel", at, score, 120, 40.0, 90, 30.0, false, true);
    }
}
