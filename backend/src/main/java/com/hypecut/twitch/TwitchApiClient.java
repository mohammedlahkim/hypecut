package com.hypecut.twitch;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.http.MediaType;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.List;

/**
 * The Twitch HTTP calls, nothing else (no state, no database).
 * <ul>
 *   <li>id.twitch.tv: OAuth (authorization code → tokens, refresh, validate, revoke)</li>
 *   <li>api.twitch.tv/helix: users (login → id) and clips</li>
 * </ul>
 */
@Component
public class TwitchApiClient {

    static final String SCOPE = "clips:edit";

    private final TwitchProperties properties;
    private final RestClient auth;
    private final RestClient helix;

    @Autowired
    public TwitchApiClient(TwitchProperties properties) {
        this(properties, RestClient.builder());
    }

    /** Tests pass a builder bound to a fake server. */
    TwitchApiClient(TwitchProperties properties, RestClient.Builder builder) {
        this.properties = properties;
        this.auth = builder.clone().baseUrl(properties.authUrl()).build();
        this.helix = builder.clone().baseUrl(properties.apiUrl()).build();
    }

    /** Where to send the browser so the user accepts "HYPECUT may create clips for you". */
    String authorizeUrl(String state) {
        return UriComponentsBuilder.fromUriString(properties.authUrl() + "/oauth2/authorize")
                .queryParam("response_type", "code")
                .queryParam("client_id", properties.clientId())
                .queryParam("redirect_uri", properties.redirectUri())
                .queryParam("scope", SCOPE)
                .queryParam("state", state)
                .encode()
                .toUriString();
    }

    Tokens exchangeCode(String code) {
        MultiValueMap<String, String> form = clientForm();
        form.add("code", code);
        form.add("grant_type", "authorization_code");
        form.add("redirect_uri", properties.redirectUri());
        return postForm("/oauth2/token", form, Tokens.class);
    }

    Tokens refresh(String refreshToken) {
        MultiValueMap<String, String> form = clientForm();
        form.add("grant_type", "refresh_token");
        form.add("refresh_token", refreshToken);
        return postForm("/oauth2/token", form, Tokens.class);
    }

    /** Who owns this token. */
    Validation validate(String accessToken) {
        return auth.get().uri("/oauth2/validate")
                .header("Authorization", "OAuth " + accessToken)
                .retrieve()
                .body(Validation.class);
    }

    void revoke(String accessToken) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", properties.clientId());
        form.add("token", accessToken);
        auth.post().uri("/oauth2/revoke").contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form)
                .retrieve().toBodilessEntity();
    }

    /** Channel name → Twitch user id (null if the channel does not exist). */
    String userId(String accessToken, String login) {
        Users users = helix.get().uri(uri -> uri.path("/helix/users").queryParam("login", login).build())
                .headers(h -> helixHeaders(h, accessToken))
                .retrieve()
                .body(Users.class);
        return users == null || users.data() == null || users.data().isEmpty() ? null : users.data().getFirst().id();
    }

    /** Asks Twitch to clip the last seconds of the live broadcast. Returns the clip id. */
    String createClip(String accessToken, String broadcasterId) {
        Clips clips = helix.post().uri(uri -> uri.path("/helix/clips").queryParam("broadcaster_id", broadcasterId).build())
                .headers(h -> helixHeaders(h, accessToken))
                .retrieve()
                .body(Clips.class);
        if (clips == null || clips.data() == null || clips.data().isEmpty()) {
            throw new IllegalStateException("Twitch returned no clip");
        }
        return clips.data().getFirst().id();
    }

    private void helixHeaders(org.springframework.http.HttpHeaders headers, String accessToken) {
        headers.setBearerAuth(accessToken);
        headers.set("Client-Id", properties.clientId());
    }

    private MultiValueMap<String, String> clientForm() {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("client_id", properties.clientId());
        form.add("client_secret", properties.clientSecret());
        return form;
    }

    private <T> T postForm(String path, MultiValueMap<String, String> form, Class<T> type) {
        return auth.post().uri(path).contentType(MediaType.APPLICATION_FORM_URLENCODED).body(form).retrieve().body(type);
    }

    record Tokens(@JsonProperty("access_token") String accessToken,
                  @JsonProperty("refresh_token") String refreshToken,
                  @JsonProperty("expires_in") long expiresIn) {
    }

    record Validation(@JsonProperty("login") String login, @JsonProperty("user_id") String userId,
                      @JsonProperty("scopes") List<String> scopes) {
    }

    record Users(@JsonProperty("data") List<User> data) {
    }

    record User(@JsonProperty("id") String id, @JsonProperty("login") String login) {
    }

    record Clips(@JsonProperty("data") List<ClipCreated> data) {
    }

    record ClipCreated(@JsonProperty("id") String id, @JsonProperty("edit_url") String editUrl) {
    }
}
