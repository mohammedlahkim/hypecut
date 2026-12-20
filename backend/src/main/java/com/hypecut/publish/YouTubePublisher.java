package com.hypecut.publish;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;

/**
 * YouTube Data API v3. A vertical video of 3 minutes or less becomes a Short by itself.
 * Upload in two steps ("resumable" protocol): describe the video, then send the file to the address YouTube gives.
 */
@Component
class YouTubePublisher implements Publisher {

    /** The narrowest permission: HYPECLUTCH can add videos, not read or change the channel. */
    static final String SCOPE = "https://www.googleapis.com/auth/youtube.upload";
    private static final String TOKEN_URL = "https://oauth2.googleapis.com/token";
    private static final String GAMING = "20";

    private final PublishProperties properties;
    private final RestClient http;

    @Autowired
    YouTubePublisher(PublishProperties properties) {
        this(properties, PublishConfig.http());
    }

    YouTubePublisher(PublishProperties properties, RestClient.Builder builder) {
        this.properties = properties;
        this.http = builder.build();
    }

    @Override
    public PublishPlatform platform() {
        return PublishPlatform.YOUTUBE;
    }

    @Override
    public boolean configured() {
        return properties.youtube().present();
    }

    @Override
    public String authorizeUrl(String state) {
        return UriComponentsBuilder.fromUriString("https://accounts.google.com/o/oauth2/v2/auth")
                .queryParam("client_id", "{id}").queryParam("redirect_uri", "{redirect}")
                .queryParam("response_type", "code").queryParam("scope", "{scope}")
                .queryParam("access_type", "offline")  // a refresh token: posting works days later
                .queryParam("prompt", "consent")       // without it, Google gives that token only the first time
                .queryParam("state", "{state}")
                .encode()
                .buildAndExpand(properties.youtube().clientId(), properties.redirectUri(platform()), SCOPE, state)
                .toUriString();
    }

    @Override
    public Tokens exchangeCode(String code) {
        MultiValueMap<String, String> form = client();
        form.add("grant_type", "authorization_code");
        form.add("code", code);
        form.add("redirect_uri", properties.redirectUri(platform()));
        Tokens tokens = token(form);
        if (tokens.scope() == null || !tokens.scope().contains(SCOPE)) { // the box can be unticked on Google's page
            throw new RefusedException("The permission to add videos was not given. Connect again and tick it.");
        }
        return tokens;
    }

    @Override
    public Tokens refresh(String refreshToken) {
        MultiValueMap<String, String> form = client();
        form.add("grant_type", "refresh_token");
        form.add("refresh_token", refreshToken);
        return token(form);
    }

    @Override
    public void revoke(Tokens tokens) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("token", tokens.refreshToken());
        http.post().uri(URI.create("https://oauth2.googleapis.com/revoke"))
                .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve().toBodilessEntity();
    }

    @Override
    public Sent send(String accessToken, Path video, Post post) throws IOException {
        Map<String, Object> description = Map.of(
                "snippet", Map.of("title", post.title(), "description", post.description(), "categoryId", GAMING),
                "status", Map.of("privacyStatus", post.privacy().name().toLowerCase(Locale.ROOT),
                        "selfDeclaredMadeForKids", false));
        try {
            ResponseEntity<Void> session = http.post()
                    .uri(URI.create("https://www.googleapis.com/upload/youtube/v3/videos?uploadType=resumable&part=snippet,status"))
                    .headers(h -> h.setBearerAuth(accessToken))
                    .header("X-Upload-Content-Type", "video/mp4")
                    .header("X-Upload-Content-Length", String.valueOf(Files.size(video)))
                    .contentType(MediaType.APPLICATION_JSON).body(description)
                    .retrieve().toBodilessEntity();
            URI address = session.getHeaders().getLocation();
            if (address == null) {
                throw new RefusedException("YouTube did not accept the video. Try again later.");
            }
            Video created = http.put().uri(address).headers(h -> h.setBearerAuth(accessToken))
                    .contentType(MediaType.parseMediaType("video/mp4")).body(new FileSystemResource(video))
                    .retrieve().body(Video.class);
            if (created == null || created.id() == null) {
                throw new RefusedException("YouTube did not confirm the video. Check your channel before trying again.");
            }
            String kept = created.status() == null ? null : created.status().privacyStatus();
            boolean changed = kept != null && !kept.equalsIgnoreCase(post.privacy().name());
            return new Sent("https://www.youtube.com/shorts/" + created.id(),
                    changed ? "YouTube kept this video " + kept + "." : null);
        } catch (RestClientResponseException e) {
            throw refused(e);
        }
    }

    private static RuntimeException refused(RestClientResponseException e) {
        String body = e.getResponseBodyAsString();
        if (body.contains("youtubeSignupRequired")) {
            return new RefusedException("This Google account has no YouTube channel. Create one, then try again.");
        }
        if (body.contains("uploadLimitExceeded")) {
            return new RefusedException("Your channel reached YouTube's upload limit. Try again tomorrow.");
        }
        if (body.contains("quotaExceeded") || body.contains("rateLimitExceeded") || e.getStatusCode().value() == 429) {
            return new RefusedException("HYPECLUTCH reached its YouTube limit for today. Try again tomorrow.");
        }
        return e;
    }

    private MultiValueMap<String, String> client() {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", properties.youtube().clientId());
        form.add("client_secret", properties.youtube().clientSecret());
        return form;
    }

    private Tokens token(MultiValueMap<String, String> form) {
        return http.post().uri(URI.create(TOKEN_URL)).contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form)
                .retrieve().body(Tokens.class);
    }

    record Video(String id, VideoStatus status) {
    }

    record VideoStatus(String privacyStatus) {
    }
}
