package com.hypecut.stream;

import com.hypecut.SignedInTestAccount;
import com.hypecut.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** End-to-end through every layer: HTTP -> controller -> service -> repository -> real PostgreSQL. */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, SignedInTestAccount.class})
class StreamApiIntegrationTests {

    @Autowired
    private MockMvcTester mvc;

    @Test
    void createdStreamCanBeFetchedByItsLocation() {
        String externalId = uniqueExternalId();

        MvcTestResult created = create(externalId);
        assertThat(created).hasStatus(201);

        String location = created.getResponse().getHeader("Location");
        assertThat(mvc.get().uri(location))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.externalId").isEqualTo(externalId);
    }

    @Test
    void obsAutoClipIsOffByDefaultAndCanBeTurnedOnAndOff() {
        String location = create(uniqueExternalId()).getResponse().getHeader("Location");
        assertThat(mvc.get().uri(location)).bodyJson().extractingPath("$.obsAutoClip").isEqualTo(false);

        assertThat(mvc.put().uri(location + "/obs-auto-clip").contentType(MediaType.APPLICATION_JSON).content("""
                {"enabled":true}
                """))
                .hasStatusOk()
                .bodyJson()
                .extractingPath("$.obsAutoClip").isEqualTo(true);
        assertThat(mvc.get().uri(location)).bodyJson().extractingPath("$.obsAutoClip").isEqualTo(true);

        assertThat(mvc.put().uri(location + "/obs-auto-clip").contentType(MediaType.APPLICATION_JSON).content("""
                {"enabled":false}
                """))
                .bodyJson()
                .extractingPath("$.obsAutoClip").isEqualTo(false);
    }

    @Test
    void registeringTheSameStreamTwiceReturns409() {
        String externalId = uniqueExternalId();

        assertThat(create(externalId)).hasStatus(201);
        assertThat(create(externalId)).hasStatus(409);
    }

    @Test
    void streamCreatedFromUrlIsTheSameAsOneCreatedFromFields() {
        String externalId = uniqueExternalId();

        // Mixed case in the URL: the parser lowercases the Twitch login...
        MvcTestResult created = mvc.post().uri("/api/streams/from-url")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"url":"https://www.twitch.tv/%s"}
                        """.formatted(externalId.toUpperCase()))
                .exchange();
        assertThat(created).hasStatus(201)
                .bodyJson()
                .extractingPath("$.externalId").isEqualTo(externalId);

        // ...so registering the same channel through the other endpoint is a duplicate.
        assertThat(create(externalId)).hasStatus(409);
    }

    @Test
    void listIsPaginated() {
        create(uniqueExternalId());
        create(uniqueExternalId());

        assertThat(mvc.get().uri("/api/streams?size=1"))
                .hasStatusOk()
                .bodyJson()
                .hasPathSatisfying("$.content", content -> assertThat(content).asArray().hasSize(1))
                .hasPathSatisfying("$.page.totalElements", total -> assertThat(total).asNumber()
                        .satisfies(n -> assertThat(n.intValue()).isGreaterThanOrEqualTo(2)));
    }

    private MvcTestResult create(String externalId) {
        return mvc.post().uri("/api/streams")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"platform":"TWITCH","sourceType":"LIVE","externalId":"%s"}
                        """.formatted(externalId))
                .exchange();
    }

    /** Tests share one database: unique ids keep them independent of each other and of execution order. */
    private static String uniqueExternalId() {
        return "channel_" + UUID.randomUUID().toString().substring(0, 8);
    }
}
