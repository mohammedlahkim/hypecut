package com.hypecut.hype;

import com.hypecut.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;

/** The multi-stream wall: one browser connection receives the scores of every watched stream. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AllStreamsLiveFeedTests {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private HypeLiveFeed liveFeed;

    @Test
    void oneConnectionReceivesTheScoresOfEveryStream() throws Exception {
        MvcResult open = mockMvc.perform(get("/api/hype/live")).andExpect(request().asyncStarted()).andReturn();

        UUID first = UUID.randomUUID();
        UUID second = UUID.randomUUID();
        liveFeed.publish(result(first, "alpha", 31));
        liveFeed.publish(result(second, "bravo", 88));

        String body = open.getResponse().getContentAsString();
        assertThat(body).contains("event:connected");
        assertThat(body).contains(first.toString()).contains("\"score\":31");
        assertThat(body).contains(second.toString()).contains("\"score\":88");
    }

    private static HypeResult result(UUID streamId, String channel, int score) {
        return new HypeResult(streamId, channel, Instant.parse("2026-12-18T20:00:00Z"), score, 40, 12.0, 20, 8.0, false, score >= 50);
    }
}
