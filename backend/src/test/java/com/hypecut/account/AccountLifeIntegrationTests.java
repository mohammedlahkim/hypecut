package com.hypecut.account;

import com.hypecut.TestcontainersConfiguration;
import com.hypecut.clip.Clip;
import com.hypecut.clip.ClipRepository;
import com.hypecut.stream.CreateStreamRequest;
import com.hypecut.stream.Platform;
import com.hypecut.stream.SourceType;
import com.hypecut.stream.StreamService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

/** A forgotten password, and leaving HYPECLUTCH. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AccountLifeIntegrationTests {

    private static final String PASSWORD = "correct horse battery";

    @Autowired
    private MockMvcTester mvc;
    @Autowired
    private AccountService accounts;
    @Autowired
    private StreamService streams;
    @Autowired
    private ClipRepository clips;
    @Autowired
    private JdbcTemplate jdbc;
    @MockitoBean
    private PasswordResets.Mailer mailer;

    private final String email = "life-" + UUID.randomUUID() + "@example.com";

    @Test
    void theLinkChangesThePasswordOnceAndClosesOpenSessions() {
        MockHttpSession session = login(PASSWORD, true);
        String code = askForLink();
        assertThat(jdbc.queryForList("SELECT token_hash FROM password_resets", String.class)).doesNotContain(code);

        assertThat(post("/api/auth/reset-password", "{\"code\":\"%s\",\"password\":\"another good one\"}".formatted(code), null)).hasStatus(204);
        assertThat(mvc.get().uri("/api/auth/me").session(session)).hasStatus(401);
        assertThat(login("another good one", false)).isNotNull();
        assertThat(post("/api/auth/reset-password", "{\"code\":\"%s\",\"password\":\"a third password\"}".formatted(code), null)).hasStatus(400);
    }

    @Test
    void askingTwiceSendsOneEmailAndAnUnknownAddressGetsTheSameAnswer() {
        login(PASSWORD, true);
        askForLink();
        assertThat(post("/api/auth/forgot-password", "{\"email\":\"%s\"}".formatted(email), null)).hasStatus(204);
        verify(mailer, times(1)).send(eq(email), any(), any());
        assertThat(post("/api/auth/forgot-password", "{\"email\":\"nobody@example.com\"}", null)).hasStatus(204);
        verify(mailer, never()).send(eq("nobody@example.com"), any(), any());
    }

    @Test
    void anOldLinkIsRefused() {
        login(PASSWORD, true);
        String code = askForLink();
        jdbc.update("UPDATE password_resets SET expires_at = now() - interval '1 minute'");
        assertThat(post("/api/auth/reset-password", "{\"code\":\"%s\",\"password\":\"another good one\"}".formatted(code), null)).hasStatus(400);
    }

    @Test
    void saysSoWhenEmailsAreNotSetUp() {
        assertThat(post("/api/auth/forgot-password", "{\"email\":\"a@example.com\"}", null)).hasStatus(503);
    }

    @Test
    void deletingTheAccountNeedsThePasswordAndRemovesEverything() {
        MockHttpSession session = login(PASSWORD, true);
        UUID id = accounts.idOf(email);
        UUID stream = streams.create(id, new CreateStreamRequest(Platform.KICK, SourceType.LIVE, "d" + System.nanoTime(), null)).id();
        Clip clip = new Clip(id, "a.mp4", 0, 30);
        UUID clipId = clips.saveAndFlush(clip).getId();

        assertThat(post("/api/auth/delete-account", "{\"password\":\"not my password\"}", session)).hasStatus(400);
        assertThat(post("/api/auth/delete-account", "{\"password\":\"%s\"}".formatted(PASSWORD), session)).hasStatus(409); // a clip is being made
        assertThat(accounts.idOf(email)).isNotNull();

        jdbc.update("UPDATE clips SET status = 'FAILED' WHERE id = ?", clipId);
        assertThat(post("/api/auth/delete-account", "{\"password\":\"%s\"}".formatted(PASSWORD), session)).hasStatus(204);
        assertThat(accounts.idOf(email)).isNull();
        assertThat(clips.existsById(clipId)).isFalse();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM streams WHERE id = ?", Integer.class, stream)).isZero();
    }

    @Test
    void aPayingAccountMustCancelFirst() {
        MockHttpSession session = login(PASSWORD, true);
        jdbc.update("UPDATE users SET subscription_status = 'active' WHERE email = ?", email);
        assertThat(post("/api/auth/delete-account", "{\"password\":\"%s\"}".formatted(PASSWORD), session)).hasStatus(409);
        assertThat(accounts.idOf(email)).isNotNull();
    }

    private String askForLink() {
        when(mailer.configured()).thenReturn(true);
        assertThat(post("/api/auth/forgot-password", "{\"email\":\"%s\"}".formatted(email), null)).hasStatus(204);
        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(mailer).send(eq(email), any(), text.capture());
        return text.getValue().split("/reset-password#")[1].split("\\s")[0];
    }

    private MockHttpSession login(String password, boolean signup) {
        MvcTestResult result = post(signup ? "/api/auth/signup" : "/api/auth/login",
                "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password), null);
        assertThat(result).hasStatus(signup ? 201 : 200);
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private MvcTestResult post(String path, String json, MockHttpSession session) {
        var request = mvc.post().uri(path).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json);
        return (session == null ? request : request.session(session)).exchange();
    }
}
