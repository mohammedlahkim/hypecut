package com.hypecut.twitch;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Twitch developer app (dev.twitch.tv/console), used to create official clips with the user's account.
 * Reading the chat does NOT need it (anonymous IRC).
 *
 * @param redirectUri must be registered as "OAuth Redirect URL" in the Twitch app, exactly
 * @param frontendUrl where the browser goes back after connecting
 */
@ConfigurationProperties("hypecut.twitch")
public record TwitchProperties(
        String clientId,
        String clientSecret,
        @DefaultValue("http://localhost:8080/api/twitch/callback") String redirectUri,
        @DefaultValue("http://localhost:4200") String frontendUrl,
        @DefaultValue("https://id.twitch.tv") String authUrl,
        @DefaultValue("https://api.twitch.tv") String apiUrl
) {

    public boolean configured() {
        return clientId != null && !clientId.isBlank() && clientSecret != null && !clientSecret.isBlank();
    }
}
