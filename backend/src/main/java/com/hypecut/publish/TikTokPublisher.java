package com.hypecut.publish;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;

/**
 * TikTok Content Posting API, "upload to inbox": the video arrives as a draft, and the user writes the caption and
 * posts it from the TikTok app. Posting directly would need a stricter review of HYPECLUTCH by TikTok.
 */
@Component
class TikTokPublisher implements Publisher {

    static final String SCOPE = "user.info.basic,video.upload";
    /** TikTok wants parts of 5 to 64 MB; the last one may be bigger (up to 128 MB). */
    static final int CHUNK = 10_000_000;
    private static final int STATUS_CHECKS = 24;

    private final PublishProperties properties;
    private final RestClient http;
    private final Duration betweenChecks;

    @Autowired
    TikTokPublisher(PublishProperties properties) {
        this(properties, PublishConfig.http(), Duration.ofSeconds(5));
    }

    TikTokPublisher(PublishProperties properties, RestClient.Builder builder, Duration betweenChecks) {
        this.properties = properties;
        this.http = builder.build();
        this.betweenChecks = betweenChecks;
    }

    @Override
    public PublishPlatform platform() {
        return PublishPlatform.TIKTOK;
    }

    @Override
    public boolean configured() {
        return properties.tiktok().present();
    }

    @Override
    public String authorizeUrl(String state) {
        return UriComponentsBuilder.fromUriString("https://www.tiktok.com/v2/auth/authorize/")
                .queryParam("client_key", "{id}").queryParam("scope", "{scope}").queryParam("response_type", "code")
                .queryParam("redirect_uri", "{redirect}").queryParam("state", "{state}")
                .encode()
                .buildAndExpand(properties.tiktok().clientId(), SCOPE, properties.redirectUri(platform()), state)
                .toUriString();
    }

    @Override
    public Tokens exchangeCode(String code) {
        MultiValueMap<String, String> form = client();
        form.add("grant_type", "authorization_code");
        form.add("code", code);
        form.add("redirect_uri", properties.redirectUri(platform()));
        Tokens tokens = token(form);
        if (tokens.scope() == null || !tokens.scope().contains("video.upload")) {
            throw new RefusedException("The permission to add videos was not given. Connect again and allow it.");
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
        MultiValueMap<String, String> form = client();
        form.add("token", tokens.accessToken());
        http.post().uri(URI.create("https://open.tiktokapis.com/v2/oauth/revoke/"))
                .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve().toBodilessEntity();
    }

    @Override
    public Sent send(String accessToken, Path video, Post post) throws IOException, InterruptedException {
        long size = Files.size(video);
        int parts = (int) Math.max(1, size / CHUNK); // rounded down: the last part takes the rest
        long partSize = Math.min(size, CHUNK);
        try {
            Started started = http.post().uri(URI.create("https://open.tiktokapis.com/v2/post/publish/inbox/video/init/"))
                    .headers(h -> h.setBearerAuth(accessToken)).contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("source_info", Map.of("source", "FILE_UPLOAD", "video_size", size,
                            "chunk_size", partSize, "total_chunk_count", parts)))
                    .retrieve().body(Started.class);
            if (started == null || started.data() == null || started.data().uploadUrl() == null) {
                throw new RefusedException("TikTok did not accept the video. Try again later.");
            }
            upload(started.data().uploadUrl(), video, size, parts, partSize);
            return waitForInbox(accessToken, started.data().publishId());
        } catch (RestClientResponseException e) {
            throw refused(e);
        }
    }

    private void upload(String url, Path video, long size, int parts, long partSize) throws IOException {
        try (InputStream in = Files.newInputStream(video)) {
            for (int part = 0; part < parts; part++) {
                long first = part * partSize;
                int length = (int) (part == parts - 1 ? size - first : partSize);
                byte[] bytes = in.readNBytes(length);
                http.put().uri(URI.create(url)).contentType(MediaType.parseMediaType("video/mp4"))
                        .header("Content-Range", "bytes %d-%d/%d".formatted(first, first + length - 1, size))
                        .body(bytes).retrieve().toBodilessEntity();
            }
        }
    }

    /** TikTok checks the video after receiving it: only then do we know whether the draft really arrived. */
    private Sent waitForInbox(String accessToken, String publishId) throws InterruptedException {
        for (int i = 0; i < STATUS_CHECKS; i++) {
            Thread.sleep(betweenChecks);
            Checked checked = http.post().uri(URI.create("https://open.tiktokapis.com/v2/post/publish/status/fetch/"))
                    .headers(h -> h.setBearerAuth(accessToken)).contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("publish_id", publishId)).retrieve().body(Checked.class);
            String status = checked == null || checked.data() == null ? "" : checked.data().status();
            if ("SEND_TO_USER_INBOX".equals(status) || "PUBLISH_COMPLETE".equals(status)) {
                return new Sent(null, "Open TikTok on your phone: the draft is in your notifications, ready to post.");
            }
            if ("FAILED".equals(status)) {
                throw new RefusedException("TikTok refused the video (%s).".formatted(checked.data().failReason()));
            }
        }
        return new Sent(null, "TikTok is still checking the video. The draft should arrive in your TikTok notifications.");
    }

    private static RuntimeException refused(RestClientResponseException e) {
        String body = e.getResponseBodyAsString();
        if (body.contains("spam_risk_too_many_pending_share")) {
            return new RefusedException("TikTok keeps 5 drafts a day at most. Post or delete some in the TikTok app, then try again.");
        }
        if (body.contains("rate_limit_exceeded") || e.getStatusCode().value() == 429) {
            return new RefusedException("Too many videos at once for TikTok. Try again in a minute.");
        }
        return e;
    }

    private MultiValueMap<String, String> client() {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_key", properties.tiktok().clientId());
        form.add("client_secret", properties.tiktok().clientSecret());
        return form;
    }

    private Tokens token(MultiValueMap<String, String> form) {
        Tokens tokens = http.post().uri(URI.create("https://open.tiktokapis.com/v2/oauth/token/"))
                .contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve().body(Tokens.class);
        if (tokens == null || tokens.accessToken() == null) { // TikTok can say no with a 200
            throw new RefusedException("TikTok refused the connection. Connect your account again.");
        }
        return tokens;
    }

    record Started(StartedData data) {
    }

    record StartedData(@JsonProperty("publish_id") String publishId, @JsonProperty("upload_url") String uploadUrl) {
    }

    record Checked(CheckedData data) {
    }

    record CheckedData(String status, @JsonProperty("fail_reason") String failReason) {
    }
}
