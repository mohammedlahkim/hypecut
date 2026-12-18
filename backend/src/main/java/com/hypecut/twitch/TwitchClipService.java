package com.hypecut.twitch;

import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Creates an official Twitch clip of a live channel, with the connected account. */
@Service
public class TwitchClipService {

    private final TwitchApiClient api;
    private final TwitchAccountService accounts;

    /** channel login → Twitch user id. A channel's id never changes, so it is asked only once. */
    private final Map<String, String> broadcasterIds = new ConcurrentHashMap<>();

    public TwitchClipService(TwitchApiClient api, TwitchAccountService accounts) {
        this.api = api;
        this.accounts = accounts;
    }

    /** Returns the public URL of the new clip. */
    public String clip(UUID ownerId, String channel) {
        try {
            return create(channel, accounts.accessToken(ownerId, false));
        } catch (HttpClientErrorException.Unauthorized e) {
            return create(channel, accounts.accessToken(ownerId, true)); // token revoked early: refresh once and retry
        }
    }

    private String create(String channel, String token) {
        String broadcasterId = broadcasterIds.get(channel);
        if (broadcasterId == null) {
            broadcasterId = api.userId(token, channel);
            if (broadcasterId == null) {
                throw new IllegalArgumentException("Twitch channel '%s' does not exist".formatted(channel));
            }
            broadcasterIds.put(channel, broadcasterId);
        }
        return "https://clips.twitch.tv/" + api.createClip(token, broadcasterId);
    }
}
