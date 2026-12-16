package com.hypecut.chat.kick;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Kick developer app credentials, read from application.properties (which reads them from .env).
 * Never hardcode them: the client secret is a password.
 */
@ConfigurationProperties("hypecut.kick")
public record KickProperties(
        String clientId,
        String clientSecret,
        @DefaultValue("https://id.kick.com") String authUrl,
        @DefaultValue("https://api.kick.com") String apiUrl
) {

    public boolean configured() {
        return clientId != null && !clientId.isBlank() && clientSecret != null && !clientSecret.isBlank();
    }
}
