package com.hypecut.stream;

import com.hypecut.account.AccountPrincipal;
import com.hypecut.shared.error.BadRequestException;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcBuilderCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import com.hypecut.shared.error.ConflictException;
import com.hypecut.shared.error.NotFoundException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;

import java.time.Instant;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

/**
 * Web slice test: loads only the MVC layer (controller, JSON, validation, exception handler).
 * The service is replaced by a mock, so we test HTTP behavior in isolation.
 */
@WebMvcTest(StreamController.class)
@Import(StreamControllerTests.SignedIn.class)
class StreamControllerTests {

    private static final AccountPrincipal ME = new AccountPrincipal(UUID.randomUUID(), "me@example.com", "x");

    /** Every request is sent logged in, with a CSRF token. */
    @TestConfiguration(proxyBeanMethods = false)
    static class SignedIn {
        @Bean
        MockMvcBuilderCustomizer signedIn() {
            return builder -> builder.defaultRequest(get("/").with(user(ME)).with(csrf()));
        }
    }

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private StreamService service;

    private static final UUID ID = UUID.fromString("019b1c2e-0000-7000-8000-000000000001");

    @Test
    void createReturns201WithLocationHeader() {
        when(service.create(any(), any())).thenReturn(new StreamResponse(ID, Platform.TWITCH, SourceType.LIVE,
                "some_channel", "Title", Instant.parse("2026-12-15T10:00:00Z"), Instant.parse("2026-12-15T10:00:00Z"), null, null, false, com.hypecut.stream.MomentAction.VIDEO));

        assertThat(post("""
                {"platform":"TWITCH","sourceType":"LIVE","externalId":"some_channel","title":"Title"}
                """))
                .hasStatus(201)
                .hasHeader("Location", "http://localhost/api/streams/" + ID)
                .bodyJson()
                .hasPathSatisfying("$.id", id -> assertThat(id).asString().isEqualTo(ID.toString()))
                .hasPathSatisfying("$.createdAt", at -> assertThat(at).asString().isEqualTo("2026-12-15T10:00:00Z"));
    }

    @Test
    void createReturns400WithFieldErrorsWhenInputIsInvalid() {
        assertThat(post("""
                {"platform":"TWITCH","externalId":"  "}
                """))
                .hasStatus(400)
                .bodyJson()
                .hasPathSatisfying("$.errors.sourceType", msg -> assertThat(msg).isNotNull())
                .hasPathSatisfying("$.errors.externalId", msg -> assertThat(msg).isNotNull());

        verifyNoInteractions(service); // invalid input never reaches the business layer
    }

    @Test
    void createReturns400ForUnknownPlatform() {
        assertThat(post("""
                {"platform":"DAILYMOTION","sourceType":"LIVE","externalId":"x"}
                """))
                .hasStatus(400);
    }

    @Test
    void createReturns409WhenStreamAlreadyExists() {
        when(service.create(any(), any())).thenThrow(new ConflictException("already registered"));

        assertThat(post("""
                {"platform":"TWITCH","sourceType":"LIVE","externalId":"some_channel"}
                """))
                .hasStatus(409)
                .bodyJson()
                .extractingPath("$.detail").isEqualTo("already registered");
    }

    @Test
    void createFromUrlReturns201WithLocationOfTheStream() {
        when(service.createFromUrl(any(), any())).thenReturn(new StreamResponse(ID, Platform.TWITCH, SourceType.LIVE,
                "kamet0", null, Instant.parse("2026-12-16T10:00:00Z"), Instant.parse("2026-12-16T10:00:00Z"), null, null, false, com.hypecut.stream.MomentAction.VIDEO));

        assertThat(mvc.post().uri("/api/streams/from-url").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"url":"https://twitch.tv/kamet0"}
                        """))
                .hasStatus(201)
                .hasHeader("Location", "http://localhost/api/streams/" + ID); // not /from-url/{id}
    }

    @Test
    void createFromUrlReturns400WithReasonForUnsupportedUrl() {
        when(service.createFromUrl(any(), any())).thenThrow(new BadRequestException("Unsupported stream URL 'x': nope"));

        assertThat(mvc.post().uri("/api/streams/from-url").contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"url":"https://dailymotion.com/someone"}
                        """))
                .hasStatus(400)
                .bodyJson()
                .extractingPath("$.detail").isEqualTo("Unsupported stream URL 'x': nope");
    }

    @Test
    void createFromUrlReturns400WhenUrlIsMissing() {
        assertThat(mvc.post().uri("/api/streams/from-url").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .hasStatus(400)
                .bodyJson()
                .hasPathSatisfying("$.errors.url", msg -> assertThat(msg).isNotNull());

        verifyNoInteractions(service);
    }

    @Test
    void getReturns404AsProblemDetail() {
        when(service.requireOwned(ME.id(), ID)).thenThrow(new NotFoundException("Stream not found"));

        assertThat(mvc.get().uri("/api/streams/{id}", ID))
                .hasStatus(404)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson()
                .extractingPath("$.status").isEqualTo(404);
    }

    @Test
    void getReturns400WhenIdIsNotAUuid() {
        assertThat(mvc.get().uri("/api/streams/not-a-uuid")).hasStatus(400);
    }

    private MockMvcTester.MockMvcRequestBuilder post(String json) {
        return mvc.post().uri("/api/streams").contentType(MediaType.APPLICATION_JSON).content(json);
    }
}
