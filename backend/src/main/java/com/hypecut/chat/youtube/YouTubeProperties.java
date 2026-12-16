package com.hypecut.chat.youtube;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

import java.time.Duration;

/**
 * YouTube Data API v3 (console.cloud.google.com → enable "YouTube Data API v3" → create an API key).
 *
 * @param minPollInterval the API is free up to 10,000 "units" a day and reading the chat costs 5 units a call:
 *                        polling every 10 s allows ~5.5 hours of chat a day. Lower = more reactive, less hours.
 */
@ConfigurationProperties("hypecut.youtube")
public record YouTubeProperties(
        String apiKey,
        @DefaultValue("https://www.googleapis.com/youtube/v3") String apiUrl,
        @DefaultValue("10s") Duration minPollInterval
) {

    public boolean configured() {
        return apiKey != null && !apiKey.isBlank();
    }
}
