package com.hypecut.publish;

import com.hypecut.SignedInTestAccount;
import com.hypecut.TestcontainersConfiguration;
import com.hypecut.account.AccountService;
import com.hypecut.clip.Clip;
import com.hypecut.clip.ClipRepository;
import com.hypecut.shared.error.NotFoundException;
import com.hypecut.vertical.VerticalService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.convention.TestBean;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/** Connecting an account and posting a vertical video, through the API, with a fake YouTube. */
@SpringBootTest
@AutoConfigureMockMvc
@Import({TestcontainersConfiguration.class, SignedInTestAccount.class})
class PublishApiIntegrationTests {

    @Autowired
    private MockMvcTester mvc;
    @Autowired
    private AccountService accounts;
    @Autowired
    private ClipRepository clips;
    @Autowired
    private PublishAccountRepository connected;

    @MockitoBean
    private VerticalService verticals;
    @TestBean
    private YouTubePublisher youtube;

    static YouTubePublisher youtube() {
        return new FakeYouTube();
    }

    private FakeYouTube fake;
    private UUID me;

    @BeforeEach
    void start() {
        fake = (FakeYouTube) youtube;
        fake.reset();
        me = SignedInTestAccount.findOrCreate(accounts).id();
        connected.deleteAll();
        when(verticals.file(any())).thenReturn(Path.of("video.mp4"));
    }

    @Test
    void connectsThenPostsTheVideo() throws Exception {
        connect();
        UUID clip = clip(me);
        assertThat(publish(clip, "YOUTUBE", "Chat went wild")).hasStatus(202);
        assertThat(waitUntilDone(clip)).contains("\"DONE\"", "https://www.youtube.com/shorts/abc");
        assertThat(fake.sent).containsExactly("token-1|Chat went wild|PRIVATE"); // private unless asked otherwise
    }

    @Test
    void refusesWithoutAConnectionOrWithoutAVideo() throws Exception {
        UUID clip = clip(me);
        assertThat(publish(clip, "YOUTUBE", "x")).hasStatus(409);
        assertThat(mvc.get().uri("/api/publish/tiktok/login")).hasStatus(503); // no keys in the tests
        connect();
        when(verticals.file(clip)).thenThrow(new NotFoundException("no vertical version"));
        assertThat(publish(clip, "YOUTUBE", "x")).hasStatus(404);
        assertThat(publish(clip(me), "YOUTUBE", "<b>")).hasStatus(400);
        assertThat(fake.sent).isEmpty();
    }

    @Test
    void aDoubleClickSendsOneVideo() throws Exception {
        connect();
        fake.gate = new CountDownLatch(1);
        UUID clip = clip(me);
        assertThat(publish(clip, "YOUTUBE", "x")).hasStatus(202);
        assertThat(publish(clip, "YOUTUBE", "x")).hasStatus(409);
        fake.gate.countDown();
        waitUntilDone(clip);
        assertThat(fake.sent).hasSize(1);
    }

    @Test
    void anExpiredTokenIsRenewedAndALostPermissionIsExplained() throws Exception {
        connect();
        expire();
        UUID clip = clip(me);
        publish(clip, "YOUTUBE", "x");
        waitUntilDone(clip);
        assertThat(fake.sent).containsExactly("renewed|x|PRIVATE");

        expire();
        fake.refuseRefresh = true;
        UUID second = clip(me);
        publish(second, "YOUTUBE", "x");
        assertThat(waitUntilDone(second)).contains("\"FAILED\"", "Connect your account again");
        assertThat(mvc.get().uri("/api/publish/accounts")).bodyText().contains("\"platform\":\"YOUTUBE\",\"configured\":true,\"connected\":false");
    }

    @Test
    void aConnectionThatWasNotStartedHereIsRefused() throws Exception {
        MvcTestResult back = mvc.get().uri("/api/publish/youtube/callback?code=c&state=forged").exchange();
        assertThat(back).hasStatus(302);
        assertThat(back.getResponse().getRedirectedUrl()).contains("/app/settings?publish=").doesNotContain("publish=connected");
        assertThat(connected.findAll()).isEmpty();
    }

    @Test
    void nobodyPostsTheClipOfSomeoneElse() throws Exception {
        connect();
        UUID other = accounts.signup("p-" + UUID.randomUUID() + "@example.com", "long-enough-password").id();
        assertThat(publish(clip(other), "YOUTUBE", "x")).hasStatus(404);
        assertThat(mvc.get().uri("/api/clips/{id}/publications", clip(other))).hasStatus(404);
    }

    private void connect() throws Exception {
        String login = mvc.get().uri("/api/publish/youtube/login").exchange().getResponse().getRedirectedUrl();
        String state = login.substring(login.indexOf("state=") + 6);
        assertThat(mvc.get().uri("/api/publish/youtube/callback?code=c&state=" + state).exchange().getResponse().getRedirectedUrl())
                .endsWith("/app/settings?publish=connected");
    }

    private void expire() {
        PublishAccount account = connected.findByOwnerIdAndPlatform(me, PublishPlatform.YOUTUBE).orElseThrow();
        account.update(new Publisher.Tokens("old", "refresh", 0, null), Instant.now());
        connected.saveAndFlush(account);
    }

    private UUID clip(UUID owner) {
        return clips.saveAndFlush(new Clip(owner, "a.mp4", 0, 30)).getId();
    }

    private MvcTestResult publish(UUID clip, String platform, String title) {
        return mvc.post().uri("/api/clips/{id}/publications", clip).contentType(MediaType.APPLICATION_JSON)
                .content("{\"platform\":\"%s\",\"title\":\"%s\"}".formatted(platform, title)).exchange();
    }

    private String waitUntilDone(UUID clip) throws Exception {
        String body = "";
        for (int i = 0; i < 100; i++) {
            body = mvc.get().uri("/api/clips/{id}/publications", clip).exchange().getResponse().getContentAsString();
            if (body.contains("DONE") || body.contains("FAILED")) break;
            Thread.sleep(50);
        }
        return body;
    }

    static class FakeYouTube extends YouTubePublisher {

        final List<String> sent = Collections.synchronizedList(new ArrayList<>());
        volatile CountDownLatch gate;
        volatile boolean refuseRefresh;

        FakeYouTube() {
            super(new PublishProperties("http://x", "http://x", new PublishProperties.Keys("id", "secret"), new PublishProperties.Keys("", "")));
        }

        void reset() {
            sent.clear();
            gate = null;
            refuseRefresh = false;
        }

        @Override
        public Tokens exchangeCode(String code) {
            return new Tokens("token-1", "refresh", 3600, SCOPE);
        }

        @Override
        public Tokens refresh(String refreshToken) {
            if (refuseRefresh) throw new RefusedException("no");
            return new Tokens("renewed", null, 3600, SCOPE);
        }

        @Override
        public void revoke(Tokens tokens) {
        }

        @Override
        public Sent send(String accessToken, Path video, Post post) {
            try {
                if (gate != null) gate.await();
            } catch (InterruptedException e) {
                throw new IllegalStateException(e);
            }
            sent.add(accessToken + "|" + post.title() + "|" + post.privacy());
            return new Sent("https://www.youtube.com/shorts/abc", null);
        }
    }
}
