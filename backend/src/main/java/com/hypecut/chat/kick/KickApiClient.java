package com.hypecut.chat.kick;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.hypecut.shared.error.BadRequestException;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;

import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.Map;

/**
 * Calls Kick's official public API (docs.kick.com) with an App Access Token (OAuth client credentials).
 */
@Component
@EnableConfigurationProperties(KickProperties.class)
public class KickApiClient {

    private final KickProperties properties;
    private final RestClient api;
    private final RestClient auth;

    private String token;
    private Instant tokenExpiresAt = Instant.EPOCH;
    private PublicKey publicKey;

    public KickApiClient(KickProperties properties) {
        this.properties = properties;
        this.api = RestClient.builder().baseUrl(properties.apiUrl()).build();
        this.auth = RestClient.builder().baseUrl(properties.authUrl()).build();
    }

    public boolean configured() {
        return properties.configured();
    }

    /** "xqc" → 676: Kick's API works with numeric user ids, users paste channel names. */
    public long broadcasterUserId(String slug) {
        ChannelsResponse response = api.get()
                .uri(uri -> uri.path("/public/v1/channels").queryParam("slug", slug).build())
                .header("Authorization", "Bearer " + token())
                .retrieve()
                .body(ChannelsResponse.class);
        if (response == null || response.data() == null || response.data().isEmpty()) {
            throw new BadRequestException("Kick channel '%s' does not exist".formatted(slug));
        }
        return response.data().getFirst().broadcasterUserId();
    }

    /** Asks Kick to POST every chat message of this channel to our webhook. Returns the subscription id. */
    public String subscribeToChat(long broadcasterUserId) {
        SubscriptionsResponse response = api.post()
                .uri("/public/v1/events/subscriptions")
                .header("Authorization", "Bearer " + token())
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                        "broadcaster_user_id", broadcasterUserId,
                        "events", List.of(Map.of("name", "chat.message.sent", "version", 1)),
                        "method", "webhook"))
                .retrieve()
                .body(SubscriptionsResponse.class);
        Subscription subscription = response == null || response.data() == null || response.data().isEmpty()
                ? null : response.data().getFirst();
        if (subscription == null || subscription.subscriptionId() == null) {
            throw new BadRequestException("Kick refused the chat subscription: %s"
                    .formatted(subscription == null ? "empty answer" : subscription.error()));
        }
        return subscription.subscriptionId();
    }

    public void unsubscribe(String subscriptionId) {
        api.delete()
                .uri(uri -> uri.path("/public/v1/events/subscriptions").queryParam("id", subscriptionId).build())
                .header("Authorization", "Bearer " + token())
                .retrieve()
                .toBodilessEntity();
    }

    /** The key Kick signs its webhooks with. Fetched once, then kept (Kick says it may rotate: restart to refresh). */
    public synchronized PublicKey publicKey() {
        if (publicKey == null) {
            PublicKeyResponse response = api.get().uri("/public/v1/public-key").retrieve().body(PublicKeyResponse.class);
            String pem = response.data().publicKey()
                    .replace("-----BEGIN PUBLIC KEY-----", "")
                    .replace("-----END PUBLIC KEY-----", "")
                    .replaceAll("\\s", "");
            try {
                publicKey = KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(Base64.getDecoder().decode(pem)));
            } catch (Exception e) {
                throw new IllegalStateException("Invalid Kick public key", e);
            }
        }
        return publicKey;
    }

    /** App Access Token, requested once and reused until shortly before it expires. */
    private synchronized String token() {
        if (!configured()) {
            throw new BadRequestException("Kick is not configured: set KICK_CLIENT_ID and KICK_CLIENT_SECRET in .env");
        }
        if (token == null || Instant.now().isAfter(tokenExpiresAt.minusSeconds(60))) {
            LinkedMultiValueMap<String, String> form = new LinkedMultiValueMap<>();
            form.add("grant_type", "client_credentials");
            form.add("client_id", properties.clientId());
            form.add("client_secret", properties.clientSecret());
            TokenResponse response = auth.post()
                    .uri("/oauth/token")
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(TokenResponse.class);
            token = response.accessToken();
            tokenExpiresAt = Instant.now().plusSeconds(response.expiresIn());
        }
        return token;
    }

    // ---- JSON shapes of Kick's responses (only the fields we use) ----

    record TokenResponse(@JsonProperty("access_token") String accessToken,
                         @JsonProperty("expires_in") long expiresIn) {
    }

    record ChannelsResponse(List<Channel> data) {
    }

    record Channel(@JsonProperty("broadcaster_user_id") long broadcasterUserId,
                   String slug) {
    }

    record SubscriptionsResponse(List<Subscription> data) {
    }

    record Subscription(@JsonProperty("subscription_id") String subscriptionId,
                        String error) {
    }

    record PublicKeyResponse(PublicKeyData data) {
    }

    record PublicKeyData(@JsonProperty("public_key") String publicKey) {
    }
}
