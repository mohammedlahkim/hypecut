package com.hypecut.chat.youtube;

import com.hypecut.chat.ChatMessage;
import com.hypecut.chat.ChatSource.ChatSubscription;
import com.hypecut.shared.error.BadRequestException;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class YouTubeChatSourceTests {

    private static final YouTubeProperties PROPERTIES =
            new YouTubeProperties("key", "https://yt.test/v3", Duration.ZERO);

    @Test
    void skipsTheBacklogThenForwardsNewMessagesUntilTheLiveEnds() {
        YouTubeApiClient api = mock(YouTubeApiClient.class);
        when(api.liveChatId("dQw4w9WgXcQ")).thenReturn("chat-1");
        when(api.messages(eq("chat-1"), isNull())).thenReturn(page("p1", null, "old 1", "old 2")); // backlog
        when(api.messages("chat-1", "p1")).thenReturn(page("p2", null, "hello", "GG"));
        when(api.messages("chat-1", "p2")).thenReturn(page("p3", "2026-12-16T20:00:00Z", "bye"));

        List<ChatMessage> received = new CopyOnWriteArrayList<>();
        ChatSubscription subscription = new YouTubeChatSource(api, PROPERTIES).subscribe("dQw4w9WgXcQ", received::add);

        await().atMost(5, TimeUnit.SECONDS).until(() -> received.size() == 3);
        assertThat(received).extracting(ChatMessage::text).containsExactly("hello", "GG", "bye");
        assertThat(received).extracting(ChatMessage::channel).containsOnly("dQw4w9WgXcQ");
        subscription.close();
    }

    @Test
    void refusesAVideoThatIsNotLive() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer youtube = MockRestServiceServer.bindTo(builder).build();
        youtube.expect(requestTo("https://yt.test/v3/videos?part=liveStreamingDetails&id=dQw4w9WgXcQ&key=key"))
                .andRespond(withSuccess("""
                        {"items":[{"liveStreamingDetails":{"actualEndTime":"2026-12-01T00:00:00Z"}}]}
                        """, MediaType.APPLICATION_JSON));
        YouTubeApiClient api = new YouTubeApiClient(PROPERTIES, builder);

        assertThatThrownBy(() -> new YouTubeChatSource(api, PROPERTIES).subscribe("dQw4w9WgXcQ", message -> { }))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("not live");
    }

    @Test
    void needsAnApiKey() {
        YouTubeProperties noKey = new YouTubeProperties("", "https://yt.test/v3", Duration.ZERO);
        YouTubeApiClient api = new YouTubeApiClient(noKey, RestClient.builder());

        assertThatThrownBy(() -> api.liveChatId("dQw4w9WgXcQ")).hasMessageContaining("YOUTUBE_API_KEY");
    }

    private static YouTubeApiClient.ChatPage page(String next, String offlineAt, String... texts) {
        List<YouTubeApiClient.Item> items = java.util.Arrays.stream(texts)
                .map(text -> new YouTubeApiClient.Item(new YouTubeApiClient.Snippet(text), new YouTubeApiClient.Author("viewer")))
                .toList();
        return new YouTubeApiClient.ChatPage(next, 1, offlineAt, items);
    }
}
