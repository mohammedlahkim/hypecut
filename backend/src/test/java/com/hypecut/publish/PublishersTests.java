package com.hypecut.publish;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/** What is sent to YouTube and TikTok, against a fake server. */
class PublishersTests {

    private static final String INIT = "https://open.tiktokapis.com/v2/post/publish/inbox/video/init/";
    private static final String STATUS = "https://open.tiktokapis.com/v2/post/publish/status/fetch/";
    private static final String YOUTUBE = "https://www.googleapis.com/upload/youtube/v3/videos?uploadType=resumable&part=snippet,status";

    private final PublishProperties properties = new PublishProperties("https://x.example", "https://x.example",
            new PublishProperties.Keys("yt-id", "yt-secret"), new PublishProperties.Keys("tt-key", "tt-secret"));
    private final RestClient.Builder builder = RestClient.builder();
    private final MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
    private final YouTubePublisher youtube = new YouTubePublisher(properties, builder);
    private final TikTokPublisher tiktok = new TikTokPublisher(properties, builder, Duration.ZERO);

    @TempDir
    private Path folder;

    @Test
    void youtubeDescribesTheVideoThenSendsTheFile() throws Exception {
        server.expect(requestTo(YOUTUBE)).andExpect(method(HttpMethod.POST))
                .andExpect(header("Authorization", "Bearer token"))
                .andExpect(header("X-Upload-Content-Length", "1234"))
                .andExpect(jsonPath("$.snippet.title").value("Chat went wild"))
                .andExpect(jsonPath("$.status.privacyStatus").value("public"))
                .andRespond(withSuccess().location(URI.create("https://upload.example/session?id=a%20b")));
        server.expect(requestTo("https://upload.example/session?id=a%20b")).andExpect(method(HttpMethod.PUT))
                .andExpect(content().contentType("video/mp4"))
                .andExpect(content().bytes(new byte[1234]))
                .andRespond(withSuccess("{\"id\":\"abc\",\"status\":{\"privacyStatus\":\"private\"}}", MediaType.APPLICATION_JSON));

        Publisher.Sent sent = youtube.send("token", video(1234), post(Publisher.Privacy.PUBLIC));

        assertThat(sent.url()).isEqualTo("https://www.youtube.com/shorts/abc");
        assertThat(sent.note()).contains("private"); // YouTube did not do what was asked: say it
        server.verify();
    }

    @Test
    void youtubeRefusalsAreExplained() {
        server.expect(requestTo(YOUTUBE)).andRespond(withStatus(HttpStatus.UNAUTHORIZED)
                .contentType(MediaType.APPLICATION_JSON).body("{\"error\":{\"errors\":[{\"reason\":\"youtubeSignupRequired\"}]}}"));
        assertThatThrownBy(() -> youtube.send("token", video(10), post(Publisher.Privacy.PRIVATE)))
                .isInstanceOf(Publisher.RefusedException.class).hasMessageContaining("no YouTube channel");
    }

    @Test
    void tiktokReceivesABigVideoInPartsAndTheLastOneTakesTheRest() throws Exception {
        int size = 2 * TikTokPublisher.CHUNK + 123;
        server.expect(requestTo(INIT))
                .andExpect(jsonPath("$.source_info.source").value("FILE_UPLOAD"))
                .andExpect(jsonPath("$.source_info.video_size").value(size))
                .andExpect(jsonPath("$.source_info.chunk_size").value(TikTokPublisher.CHUNK))
                .andExpect(jsonPath("$.source_info.total_chunk_count").value(2))
                .andRespond(withSuccess("{\"data\":{\"publish_id\":\"p1\",\"upload_url\":\"https://up.example/v?t=1\"}}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://up.example/v?t=1")).andExpect(method(HttpMethod.PUT))
                .andExpect(header("Content-Range", "bytes 0-9999999/20000123")).andRespond(withStatus(HttpStatus.PARTIAL_CONTENT));
        server.expect(requestTo("https://up.example/v?t=1"))
                .andExpect(header("Content-Range", "bytes 10000000-20000122/20000123")).andRespond(withStatus(HttpStatus.CREATED));
        server.expect(requestTo(STATUS)).andRespond(withSuccess("{\"data\":{\"status\":\"PROCESSING_UPLOAD\"}}", MediaType.APPLICATION_JSON));
        server.expect(requestTo(STATUS)).andExpect(jsonPath("$.publish_id").value("p1"))
                .andRespond(withSuccess("{\"data\":{\"status\":\"SEND_TO_USER_INBOX\"}}", MediaType.APPLICATION_JSON));

        assertThat(tiktok.send("token", video(size), post(Publisher.Privacy.PUBLIC)).note()).contains("Open TikTok on your phone");
        server.verify();
    }

    @Test
    void aSmallVideoIsSentWholeToTikTokAndItsRefusalIsSaid() {
        server.expect(requestTo(INIT)).andExpect(jsonPath("$.source_info.chunk_size").value(500))
                .andExpect(jsonPath("$.source_info.total_chunk_count").value(1))
                .andRespond(withSuccess("{\"data\":{\"publish_id\":\"p1\",\"upload_url\":\"https://up.example/v\"}}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://up.example/v")).andExpect(header("Content-Range", "bytes 0-499/500")).andRespond(withStatus(HttpStatus.CREATED));
        server.expect(requestTo(STATUS)).andRespond(withSuccess("{\"data\":{\"status\":\"FAILED\",\"fail_reason\":\"duration_check_failed\"}}", MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> tiktok.send("token", video(500), post(Publisher.Privacy.PUBLIC))).hasMessageContaining("duration_check_failed");
    }

    @Test
    void connectingNeedsThePermissionToAddVideos() {
        server.expect(requestTo("https://oauth2.googleapis.com/token"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("client_secret=yt-secret")))
                .andRespond(withSuccess("{\"access_token\":\"a\",\"refresh_token\":\"r\",\"expires_in\":3600,\"scope\":\"openid\"}", MediaType.APPLICATION_JSON));
        assertThatThrownBy(() -> youtube.exchangeCode("code")).hasMessageContaining("permission");

        assertThat(youtube.authorizeUrl("s1")).contains("access_type=offline", "state=s1",
                "redirect_uri=https%3A%2F%2Fx.example%2Fapi%2Fpublish%2Fyoutube%2Fcallback").doesNotContain("secret");
        assertThat(tiktok.authorizeUrl("s1")).contains("client_key=tt-key", "video.upload").doesNotContain("secret");
    }

    private static Publisher.Post post(Publisher.Privacy privacy) {
        return new Publisher.Post("Chat went wild", "", privacy);
    }

    private Path video(int size) throws Exception {
        return Files.write(folder.resolve("v.mp4"), new byte[size]);
    }
}
