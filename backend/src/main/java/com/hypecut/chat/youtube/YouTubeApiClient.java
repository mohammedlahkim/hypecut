package com.hypecut.chat.youtube;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.hypecut.shared.error.BadRequestException;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.util.List;

/** The two YouTube calls we need: "which live chat belongs to this video?" and "new messages of that chat". */
@Component
@EnableConfigurationProperties(YouTubeProperties.class)
public class YouTubeApiClient {

    private final YouTubeProperties properties;
    private final RestClient api;

    @Autowired
    public YouTubeApiClient(YouTubeProperties properties) {
        this(properties, RestClient.builder());
    }

    /** Tests pass a builder bound to a fake server. */
    YouTubeApiClient(YouTubeProperties properties, RestClient.Builder builder) {
        this.properties = properties;
        this.api = builder.clone().baseUrl(properties.apiUrl()).build();
    }

    public boolean configured() {
        return properties.configured();
    }

    /** The id of the video's live chat. 400 if the video is not live right now. */
    String liveChatId(String videoId) {
        requireConfigured();
        Videos videos = api.get()
                .uri(uri -> uri.path("/videos").queryParam("part", "liveStreamingDetails")
                        .queryParam("id", videoId).queryParam("key", properties.apiKey()).build())
                .retrieve()
                .body(Videos.class);
        if (videos == null || videos.items() == null || videos.items().isEmpty()) {
            throw new BadRequestException("YouTube video '%s' not found".formatted(videoId));
        }
        LiveDetails live = videos.items().getFirst().liveStreamingDetails();
        if (live == null || live.activeLiveChatId() == null) {
            throw new BadRequestException("YouTube video '%s' is not live right now (or its chat is disabled)".formatted(videoId));
        }
        return live.activeLiveChatId();
    }

    /** Messages after {@code pageToken} (null = the most recent ones). */
    ChatPage messages(String liveChatId, String pageToken) {
        return api.get()
                .uri(uri -> {
                    uri.path("/liveChat/messages").queryParam("liveChatId", liveChatId)
                            .queryParam("part", "snippet,authorDetails").queryParam("maxResults", 2000)
                            .queryParam("key", properties.apiKey());
                    if (pageToken != null) {
                        uri.queryParam("pageToken", pageToken);
                    }
                    return uri.build();
                })
                .retrieve()
                .body(ChatPage.class);
    }

    private void requireConfigured() {
        if (!properties.configured()) {
            throw new BadRequestException("YouTube is not configured: set YOUTUBE_API_KEY in .env");
        }
    }

    record Videos(@JsonProperty("items") List<Video> items) {
    }

    record Video(@JsonProperty("liveStreamingDetails") LiveDetails liveStreamingDetails) {
    }

    record LiveDetails(@JsonProperty("activeLiveChatId") String activeLiveChatId) {
    }

    record ChatPage(@JsonProperty("nextPageToken") String nextPageToken,
                    @JsonProperty("pollingIntervalMillis") long pollingIntervalMillis,
                    @JsonProperty("offlineAt") String offlineAt,
                    @JsonProperty("items") List<Item> items) {
    }

    record Item(@JsonProperty("snippet") Snippet snippet, @JsonProperty("authorDetails") Author authorDetails) {
    }

    record Snippet(@JsonProperty("displayMessage") String displayMessage) {
    }

    record Author(@JsonProperty("displayName") String displayName) {
    }
}
