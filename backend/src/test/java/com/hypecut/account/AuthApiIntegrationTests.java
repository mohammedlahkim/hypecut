package com.hypecut.account;

import com.hypecut.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

/** Sign up, log in, log out, and what a visitor without a session may not do. Real PostgreSQL, real security filters. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class AuthApiIntegrationTests {

    private static final String PASSWORD = "correct horse battery";

    @Autowired
    private MockMvcTester mvc;

    @Test
    void signingUpLogsTheNewAccountInWithFifteenFreeTries() throws Exception {
        String email = uniqueEmail();
        MvcTestResult signup = signup(email, PASSWORD);

        assertThat(signup).hasStatus(201).bodyJson().extractingPath("$.email").isEqualTo(email);
        assertThat(signup.getResponse().getContentAsString()).doesNotContain(PASSWORD).doesNotContainIgnoringCase("hash");

        MvcTestResult me = mvc.get().uri("/api/auth/me").session(session(signup)).exchange();
        assertThat(me).hasStatusOk().bodyJson().extractingPath("$.freeTriesLeft").isEqualTo(15);
        assertThat(me).bodyJson().extractingPath("$.pro").isEqualTo(false);
    }

    @Test
    void anEmailCanOnlyBeUsedOnceWhateverItsCase() {
        String email = uniqueEmail();
        assertThat(signup(email, PASSWORD)).hasStatus(201);
        assertThat(signup(email.toUpperCase(), PASSWORD)).hasStatus(409);
    }

    @Test
    void aShortPasswordOrABadEmailIsRefused() {
        assertThat(signup(uniqueEmail(), "short")).hasStatus(400);
        assertThat(signup("not-an-email", PASSWORD)).hasStatus(400);
    }

    @Test
    void loginNeedsTheRightPassword() {
        String email = uniqueEmail();
        signup(email, PASSWORD);

        assertThat(login(email, "wrong password!")).hasStatus(401);
        MvcTestResult ok = login(email.toUpperCase(), PASSWORD);
        assertThat(ok).hasStatusOk().bodyJson().extractingPath("$.email").isEqualTo(email);
        assertThat(mvc.get().uri("/api/auth/me").session(session(ok))).hasStatusOk();
    }

    @Test
    void tooManyWrongPasswordsLockTheEmailForAWhile() {
        String email = uniqueEmail();
        signup(email, PASSWORD);
        for (int i = 0; i < LoginAttempts.MAX_FAILURES; i++) {
            assertThat(login(email, "wrong password!")).hasStatus(401);
        }
        assertThat(login(email, PASSWORD)).hasStatus(429);
    }

    @Test
    void loggingOutEndsTheSession() {
        MvcTestResult signup = signup(uniqueEmail(), PASSWORD);
        MockHttpSession session = session(signup);

        assertThat(mvc.post().uri("/api/auth/logout").session(session).with(csrf())).hasStatus(204);
        assertThat(mvc.get().uri("/api/auth/me").session(session)).hasStatus(401);
    }

    @Test
    void withoutASessionTheApiAnswers401() {
        assertThat(mvc.get().uri("/api/auth/me")).hasStatus(401);
        assertThat(mvc.get().uri("/api/streams")).hasStatus(401);
        assertThat(mvc.get().uri("/api/hype/live")).hasStatus(401);
    }

    @Test
    void theHealthCheckAndThePlansArePublic() {
        assertThat(mvc.get().uri("/actuator/health")).hasStatusOk();
        assertThat(mvc.get().uri("/api/billing/plans")).hasStatusOk();
    }

    @Test
    void aChangeWithoutTheCsrfTokenIsRefused() {
        assertThat(mvc.post().uri("/api/auth/signup").contentType(MediaType.APPLICATION_JSON)
                .content(credentials(uniqueEmail(), PASSWORD))).hasStatus(403);
    }

    private MvcTestResult signup(String email, String password) {
        return mvc.post().uri("/api/auth/signup").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(credentials(email, password)).exchange();
    }

    private MvcTestResult login(String email, String password) {
        return mvc.post().uri("/api/auth/login").with(csrf()).contentType(MediaType.APPLICATION_JSON)
                .content(credentials(email, password)).exchange();
    }

    private static MockHttpSession session(MvcTestResult result) {
        return (MockHttpSession) result.getRequest().getSession(false);
    }

    private static String credentials(String email, String password) {
        return """
                {"email":"%s","password":"%s"}
                """.formatted(email, password);
    }

    private static String uniqueEmail() {
        return "player-" + UUID.randomUUID().toString().substring(0, 8) + "@example.com";
    }
}
